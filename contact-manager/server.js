const http = require('http');
const fs = require('fs');
const path = require('path');
const { execSync } = require('child_process');

const PORT = 3000;
const CONTACTS_FILE = path.join(__dirname, 'contacts.json');
const DRAWABLE_DIR = path.join(__dirname, '..', 'app', 'src', 'main', 'res', 'drawable');
const MAIN_ACTIVITY = path.join(__dirname, '..', 'app', 'src', 'main', 'java', 'com', 'accessibility', 'whatsappcall', 'MainActivity.kt');
const ADB_PATH = path.join(process.env.LOCALAPPDATA || '', 'Android', 'Sdk', 'platform-tools', 'adb.exe');

if (!fs.existsSync(CONTACTS_FILE)) {
    fs.writeFileSync(CONTACTS_FILE, '[]');
}

function readContacts() {
    return JSON.parse(fs.readFileSync(CONTACTS_FILE, 'utf8'));
}

function writeContacts(contacts) {
    fs.writeFileSync(CONTACTS_FILE, JSON.stringify(contacts, null, 2));
}

function parseBody(req) {
    return new Promise((resolve) => {
        const chunks = [];
        req.on('data', chunk => chunks.push(chunk));
        req.on('end', () => {
            try { resolve(JSON.parse(Buffer.concat(chunks).toString())); }
            catch (e) { resolve({}); }
        });
    });
}

function getMimeType(ext) {
    const types = { '.jpg': 'image/jpeg', '.jpeg': 'image/jpeg', '.png': 'image/png', '.webp': 'image/webp' };
    return types[ext.toLowerCase()] || 'application/octet-stream';
}

function sanitizeName(name) {
    const map = { 'ç':'c','ş':'s','ğ':'g','ı':'i','ö':'o','ü':'u','Ç':'c','Ş':'s','Ğ':'g','İ':'i','Ö':'o','Ü':'u' };
    return name.toLowerCase().replace(/[çşğıöüÇŞĞİÖÜ]/g, c => map[c]||c).replace(/[^a-z0-9]/g, '').substring(0,30) || 'kisi';
}

// =====================================================
// TELEFONDAN KİŞİLERİ ÇEK (ADB ile)
// =====================================================
function getPhoneContacts() {
    try {
        if (!fs.existsSync(ADB_PATH)) return [];

        // 1. Fotoğrafı olan kişileri al (isim + photo_uri)
        const photoResult = execSync(
            `"${ADB_PATH}" shell "content query --uri content://com.android.contacts/contacts --projection display_name:photo_uri:_id --where 'photo_uri IS NOT NULL'"`,
            { encoding: 'utf8', timeout: 10000 }
        );

        const photoContacts = {};
        photoResult.split('\n').forEach(line => {
            const nameMatch = line.match(/display_name=([^,]+)/);
            const idMatch = line.match(/_id=(\d+)/);
            if (nameMatch && idMatch) {
                photoContacts[idMatch[1]] = { 
                    name: nameMatch[1].trim(), 
                    id: idMatch[1], 
                    phone: ''
                };
            }
        });

        // 2. Tüm telefon numaralarını al
        const dataResult = execSync(
            `"${ADB_PATH}" shell content query --uri content://com.android.contacts/data --projection display_name:data1:contact_id`,
            { encoding: 'utf8', timeout: 15000 }
        );

        // Telefon numaralarını eşleştir
        dataResult.split('\n').forEach(line => {
            const nameMatch = line.match(/display_name=([^,]+)/);
            const dataMatch = line.match(/data1=([^,]+)/);
            const idMatch = line.match(/contact_id=(\d+)/);

            if (nameMatch && dataMatch && idMatch) {
                const data1 = dataMatch[1].trim();
                const contactId = idMatch[1];
                // Telefon numarası gibi görünen veriler (rakam, +, boşluk, - içerenler)
                if (/^[\d\s\+\-\(\);]+$/.test(data1) && data1.length >= 7) {
                    if (photoContacts[contactId] && !photoContacts[contactId].phone) {
                        photoContacts[contactId].phone = data1.replace(/[\s\-\(\)]/g, '');
                    }
                }
            }
        });

        let phoneContactsArray = Object.values(photoContacts);
        
        // Load custom sort order
        let sortOrder = [];
        const sortFile = path.join(__dirname, 'phone_sort.json');
        if (fs.existsSync(sortFile)) {
            try { sortOrder = JSON.parse(fs.readFileSync(sortFile)); } catch(e) {}
        }
        
        // Sort the array
        phoneContactsArray.sort((a, b) => {
            let indexA = sortOrder.indexOf(a.id);
            let indexB = sortOrder.indexOf(b.id);
            if (indexA === -1) indexA = 999999;
            if (indexB === -1) indexB = 999999;
            return indexA - indexB;
        });
        
        return phoneContactsArray.filter(c => c.phone);
    } catch (e) {
        console.error('ADB hatası:', e.message);
        return [];
    }
}



function deployToApp(contacts) {
    const lines = contacts.map(c =>
        `        kisiEkleManuel("${c.name}", "${c.phone}", R.drawable.${c.imageName})`
    ).join('\n');

        let phoneSortOrder = [];
        const sortFile = path.join(__dirname, 'phone_sort.json');
        if (fs.existsSync(sortFile)) {
            try { phoneSortOrder = JSON.parse(fs.readFileSync(sortFile)); } catch(e) {}
        }
        const sortOrderStr = phoneSortOrder.map(id => `"${id}"`).join(", ");

        let mainActivity = fs.readFileSync(MAIN_ACTIVITY, 'utf8');
        
        // Add or replace customSortOrder variable
        if (mainActivity.match(/val customSortOrder = listOf.*?\(.*?\)/)) {
            mainActivity = mainActivity.replace(
                /val customSortOrder = listOf.*?\(.*?\)/,
                `val customSortOrder = listOf<String>(${sortOrderStr})`
            );
        } else {
            mainActivity = mainActivity.replace(
                'val uniqueContacts = mutableSetOf<String>()',
                `val customSortOrder = listOf<String>(${sortOrderStr})\n        val uniqueContacts = mutableSetOf<String>()`
            );
        }
    const startMarker = '// ===== MANUEL KİŞİLER BAŞLANGIÇ =====';
    const endMarker = '// ===== MANUEL KİŞİLER BİTİŞ =====';
    const startIdx = mainActivity.indexOf(startMarker);
    const endIdx = mainActivity.indexOf(endMarker);

    if (startIdx === -1 || endIdx === -1) {
        throw new Error('MainActivity.kt içinde işaretleyiciler bulunamadı!');
    }

    const before = mainActivity.substring(0, startIdx + startMarker.length);
    const after = mainActivity.substring(endIdx);
    
    const newCode = before + '\n' + (lines.length > 0 ? lines + '\n        ' : '        ') + after;
    fs.writeFileSync(MAIN_ACTIVITY, newCode, 'utf8');
}

// =====================================================
// HTTP SERVER
// =====================================================
const server = http.createServer(async (req, res) => {
    const url = new URL(req.url, `http://localhost:${PORT}`);

    res.setHeader('Access-Control-Allow-Origin', '*');
    res.setHeader('Access-Control-Allow-Methods', 'GET,POST,PUT,DELETE,OPTIONS');
    res.setHeader('Access-Control-Allow-Headers', 'Content-Type');
    if (req.method === 'OPTIONS') { res.writeHead(200); res.end(); return; }

    // Ana sayfa
    if (url.pathname === '/' && req.method === 'GET') {
        res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
        res.end(fs.readFileSync(path.join(__dirname, 'index.html'), 'utf8'));
        return;
    }

    // Manuel kişileri getir
    if (url.pathname === '/api/contacts' && req.method === 'GET') {
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify(readContacts()));
        return;
    }

    // MANUEL KİŞİ SİL
    if (url.pathname.startsWith('/api/contacts/') && req.method === 'DELETE') {
        const contactId = parseInt(url.pathname.replace('/api/contacts/', ''), 10);
        let contacts = readContacts();
        const contactIndex = contacts.findIndex(c => c.id === contactId);
        
        if (contactIndex !== -1) {
            const contact = contacts[contactIndex];
            // Resim dosyasını sil (isteğe bağlı ama diski temiz tutar)
            const imgPath = path.join(DRAWABLE_DIR, contact.imageName + '.jpg');
            if (fs.existsSync(imgPath)) fs.unlinkSync(imgPath);
            
            contacts.splice(contactIndex, 1);
            writeContacts(contacts);
            res.writeHead(200, { 'Content-Type': 'application/json' });
            res.end(JSON.stringify({ success: true }));
        } else {
            res.writeHead(404);
            res.end('Kişi bulunamadı');
        }
        return;
    }

    // MANUEL KİŞİ SIRASINI DEĞİŞTİR
    if (url.pathname.startsWith('/api/contacts/') && url.pathname.endsWith('/move') && req.method === 'POST') {
        const parts = url.pathname.split('/');
        const contactId = parseInt(parts[3], 10);
        const body = await parseBody(req);
        const direction = body.direction; // 'up' or 'down'
        
        let contacts = readContacts();
        const index = contacts.findIndex(c => c.id === contactId);
        
        if (index !== -1) {
            if (direction === 'up' && index > 0) {
                const temp = contacts[index - 1];
                contacts[index - 1] = contacts[index];
                contacts[index] = temp;
                writeContacts(contacts);
            } else if (direction === 'down' && index < contacts.length - 1) {
                const temp = contacts[index + 1];
                contacts[index + 1] = contacts[index];
                contacts[index] = temp;
                writeContacts(contacts);
            }
            res.writeHead(200, { 'Content-Type': 'application/json' });
            res.end(JSON.stringify({ success: true }));
        } else {
            res.writeHead(404);
            res.end('Kişi bulunamadı');
        }
        return;
    }

    // TELEFON KİŞİLERİNİ GETİR (ADB)
    if (url.pathname === '/api/phone-contacts' && req.method === 'GET') {
        const phoneContacts = getPhoneContacts();
        
        // Toplu fotoğraf çekme
        try {
            const localPhotosDir = path.join(__dirname, 'photos');
            if (!fs.existsSync(localPhotosDir)) fs.mkdirSync(localPhotosDir);
            execSync(`"${ADB_PATH}" pull "/sdcard/Android/data/com.accessibility.whatsappcall/files/photos/." "${localPhotosDir}"`, { stdio: 'ignore', timeout: 30000 });
        } catch (e) {
            console.log('Bulk photo pull error:', e.message);
        }

        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify(phoneContacts));
        return;
    }

    // TELEFON KİŞİSİNİ SIRASINI DEĞİŞTİR
    if (url.pathname.startsWith('/api/phone-contacts/') && url.pathname.endsWith('/move') && req.method === 'POST') {
        const parts = url.pathname.split('/');
        const contactId = parts[3];
        const body = await parseBody(req);
        const direction = body.direction; // 'up' or 'down'
        
        let phoneContacts = getPhoneContacts(); // This returns them in current sorted order
        let order = phoneContacts.map(c => c.id);
        
        const index = order.indexOf(contactId);
        if (index !== -1) {
            if (direction === 'up' && index > 0) {
                const temp = order[index - 1];
                order[index - 1] = order[index];
                order[index] = temp;
            } else if (direction === 'down' && index < order.length - 1) {
                const temp = order[index + 1];
                order[index + 1] = order[index];
                order[index] = temp;
            }
            fs.writeFileSync(path.join(__dirname, 'phone_sort.json'), JSON.stringify(order, null, 2));
            res.writeHead(200, { 'Content-Type': 'application/json' });
            res.end(JSON.stringify({ success: true }));
        } else {
            res.writeHead(404);
            res.end('Kişi bulunamadı');
        }
        return;
    }

    // TELEFON KİŞİSİNİ SİL (ADB)
    if (url.pathname.startsWith('/api/phone-contacts/') && req.method === 'DELETE') {
        const contactId = url.pathname.replace('/api/phone-contacts/', '');
        try {
            // Android rehberinden tam silmek için raw_contacts tablosundan contact_id ile silmeliyiz
            execSync(`"${ADB_PATH}" shell "content delete --uri content://com.android.contacts/raw_contacts --where 'contact_id=${contactId}'"`);
            res.writeHead(200, { 'Content-Type': 'application/json' });
            res.end(JSON.stringify({ success: true }));
        } catch (e) {
            res.writeHead(500, { 'Content-Type': 'application/json' });
            res.end(JSON.stringify({ error: 'Telefondan silme başarısız: ' + e.message }));
        }
        return;
    }

    // TELEFON FOTOĞRAFI GETİR (LOKAL)
    if (url.pathname.startsWith('/api/phone-photo/') && req.method === 'GET') {
        const photoId = url.pathname.replace('/api/phone-photo/', '');
        const localPath = path.join(__dirname, 'photos', photoId + '.jpg');
        
        if (fs.existsSync(localPath)) {
            const data = fs.readFileSync(localPath);
            if (data.length > 100) {
                res.writeHead(200, { 'Content-Type': 'image/jpeg' });
                res.end(data);
                return;
            }
        }
        
        res.writeHead(404);
        res.end('Fotoğraf bulunamadı');
        return;
    }

    // TELEFON KİŞİSİNİ MANUEL LİSTEYE AKTAR
    if (url.pathname === '/api/import-phone-contact' && req.method === 'POST') {
        const body = await parseBody(req);
        const contacts = readContacts();
        const imageName = sanitizeName(body.name);

        // Fotoğrafı drawable'a kaydet
        const localPath = path.join(__dirname, 'photos', body.photoId + '.jpg');
        if (fs.existsSync(localPath) && fs.statSync(localPath).size > 100) {
            const photo = fs.readFileSync(localPath);
            fs.writeFileSync(path.join(DRAWABLE_DIR, imageName + '.jpg'), photo);
        } else {
            res.writeHead(400, { 'Content-Type': 'application/json' });
            res.end(JSON.stringify({ error: 'Telefon fotoğrafı bulunamadı!' }));
            return;
        }

        const newContact = {
            id: Date.now(),
            name: body.name,
            phone: body.phone,
            imageName: imageName
        };

        contacts.push(newContact);
        writeContacts(contacts);

        res.writeHead(201, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify(newContact));
        return;
    }

    // Yeni kişi ekle
    if (url.pathname === '/api/contacts' && req.method === 'POST') {
        const body = await parseBody(req);
        const contacts = readContacts();
        const imageName = body.imageName || sanitizeName(body.name);
        const newContact = { id: Date.now(), name: body.name || 'İsimsiz', phone: body.phone || '', imageName };

        if (body.imageData) {
            const ext = body.imageExt || '.jpg';
            fs.writeFileSync(path.join(DRAWABLE_DIR, imageName + ext), Buffer.from(body.imageData, 'base64'));
        }

        contacts.push(newContact);
        writeContacts(contacts);
        res.writeHead(201, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify(newContact));
        return;
    }

    // Kişi güncelle
    if (url.pathname.startsWith('/api/contacts/') && req.method === 'PUT') {
        const id = parseInt(url.pathname.split('/').pop());
        const body = await parseBody(req);
        const contacts = readContacts();
        const idx = contacts.findIndex(c => c.id === id);
        if (idx === -1) { res.writeHead(404); res.end('Bulunamadı'); return; }

        if (body.name) contacts[idx].name = body.name;
        if (body.phone) contacts[idx].phone = body.phone;
        if (body.imageName) contacts[idx].imageName = body.imageName;
        if (body.imageData) {
            fs.writeFileSync(path.join(DRAWABLE_DIR, contacts[idx].imageName + (body.imageExt||'.jpg')), Buffer.from(body.imageData, 'base64'));
        }

        writeContacts(contacts);
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify(contacts[idx]));
        return;
    }

    // Kişi sil
    if (url.pathname.startsWith('/api/contacts/') && req.method === 'DELETE') {
        const id = parseInt(url.pathname.split('/').pop());
        let contacts = readContacts();
        contacts = contacts.filter(c => c.id !== id);
        writeContacts(contacts);
        res.writeHead(200); res.end('OK');
        return;
    }

    // Drawable resim göster
    if (url.pathname.startsWith('/api/image/') && req.method === 'GET') {
        const imageName = decodeURIComponent(url.pathname.replace('/api/image/', ''));
        for (const ext of ['.jpg','.jpeg','.png','.webp']) {
            const filePath = path.join(DRAWABLE_DIR, imageName + ext);
            if (fs.existsSync(filePath)) {
                res.writeHead(200, { 'Content-Type': getMimeType(ext) });
                res.end(fs.readFileSync(filePath));
                return;
            }
        }
        res.writeHead(404); res.end('Resim bulunamadı');
        return;
    }

    // Deploy
    if (url.pathname === '/api/deploy' && req.method === 'POST') {
        try {
            deployToApp(readContacts());
            res.writeHead(200, { 'Content-Type': 'application/json' });
            res.end(JSON.stringify({ success: true, message: `${readContacts().length} kişi uygulamaya yazıldı! Android Studio'da Play tuşuna basın.` }));
        } catch (e) {
            res.writeHead(500, { 'Content-Type': 'application/json' });
            res.end(JSON.stringify({ success: false, message: e.message }));
        }
        return;
    }

    res.writeHead(404); res.end('Sayfa bulunamadı');
});

server.listen(PORT, () => {
    console.log('');
    console.log('============================================');
    console.log('   KOLAY ARAMA - KİŞİ YÖNETİM PANELİ');
    console.log('============================================');
    console.log(`   Tarayıcıda açın: http://localhost:${PORT}`);
    console.log('   ADB: ' + (fs.existsSync(ADB_PATH) ? 'BAĞLI ✓' : 'BULUNAMADI ✗'));
    console.log('============================================');
    console.log('');
});
