const cp = require('child_process');
const fs = require('fs');
const path = require('path');
const ADB_PATH = path.join(process.env.LOCALAPPDATA || '', 'Android', 'Sdk', 'platform-tools', 'adb.exe');
const contactId = '271';
const tempPath = path.join(__dirname, 'temp_' + contactId + '.jpg');
try {
    console.log('Pulling to:', tempPath);
    console.log('Command:', `"${ADB_PATH}" pull "/sdcard/Android/data/com.accessibility.whatsappcall/files/photos/${contactId}.jpg" "${tempPath}"`);
    const output = cp.execSync(`"${ADB_PATH}" pull "/sdcard/Android/data/com.accessibility.whatsappcall/files/photos/${contactId}.jpg" "${tempPath}"`);
    console.log('Output:', output.toString());
    console.log('Exists?', fs.existsSync(tempPath));
    if (fs.existsSync(tempPath)) { fs.unlinkSync(tempPath); }
} catch (e) {
    console.log('Error:', e.message, e.stderr ? e.stderr.toString() : '');
}
