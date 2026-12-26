use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jint, jstring};
use jni::JNIEnv;
use serde::Serialize;
use std::ffi::CString;
use std::fs;
use std::path::Path;
use std::time::UNIX_EPOCH;

#[derive(Serialize)]
struct FileEntry {
    name: String,
    path: String,
    is_dir: bool,
    size: u64,
    modified: u64,
    child_dirs: usize,
    child_files: usize,
}

#[derive(Serialize)]
struct StorageStats {
    total: u64,
    free: u64,
}

#[no_mangle]
pub extern "system" fn Java_com_aminsambung_afile_RustBridge_listDir(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
    show_hidden: jboolean,
    sort_by: jint,
) -> jstring {
    let path_str: String = env.get_string(&path).map(|s| s.into()).unwrap_or_default();
    let show_h = show_hidden != 0;
    let mut entries: Vec<FileEntry> = Vec::new();

    if let Ok(read_dir) = fs::read_dir(&path_str) {
        for item in read_dir.flatten() {
            let name = item.file_name().to_string_lossy().to_string();
            if !show_h && name.starts_with('.') {
                continue;
            }
            let p = item.path();
            let meta = match item.metadata() {
                Ok(m) => m,
                Err(_) => continue,
            };
            let is_dir = meta.is_dir();
            let size = if is_dir { 0 } else { meta.len() };
            let modified = meta
                .modified()
                .ok()
                .and_then(|t| t.duration_since(UNIX_EPOCH).ok())
                .map(|d| d.as_secs())
                .unwrap_or(0);

            let (mut c_dirs, mut c_files) = (0usize, 0usize);
            if is_dir {
                if let Ok(sub) = fs::read_dir(&p) {
                    for s in sub.flatten().take(200) {
                        if let Ok(sm) = s.metadata() {
                            if sm.is_dir() {
                                c_dirs += 1;
                            } else {
                                c_files += 1;
                            }
                        }
                    }
                }
            }

            entries.push(FileEntry {
                name,
                path: p.to_string_lossy().to_string(),
                is_dir,
                size,
                modified,
                child_dirs: c_dirs,
                child_files: c_files,
            });
        }
    }

    entries.sort_by(|a, b| {
        if a.is_dir != b.is_dir {
            return b.is_dir.cmp(&a.is_dir);
        }
        match sort_by {
            1 => b.modified.cmp(&a.modified),
            2 => b.size.cmp(&a.size),
            _ => a.name.to_lowercase().cmp(&b.name.to_lowercase()),
        }
    });

    let json = serde_json::to_string(&entries).unwrap_or_else(|_| "[]".to_string());
    env.new_string(json).unwrap().into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_aminsambung_afile_RustBridge_getStorageStats(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
) -> jstring {
    let path_str: String = env.get_string(&path).map(|s| s.into()).unwrap_or_default();
    let mut stats = StorageStats { total: 0, free: 0 };

    if let Ok(c_path) = CString::new(path_str) {
        unsafe {
            let mut vfs: libc::statvfs = std::mem::zeroed();
            if libc::statvfs(c_path.as_ptr(), &mut vfs) == 0 {
                stats.total = (vfs.f_blocks as u64) * (vfs.f_frsize as u64);
                stats.free = (vfs.f_bavail as u64) * (vfs.f_frsize as u64);
            }
        }
    }

    // Perbaikan: menggunakan raw string literal r#"..."# agar tidak perlu escape kutip
    let json = serde_json::to_string(&stats)
        .unwrap_or_else(|_| r#"{"total":0,"free":0}"#.to_string());
    env.new_string(json).unwrap().into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_aminsambung_afile_RustBridge_createDir(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
) -> jboolean {
    let p: String = env.get_string(&path).map(|s| s.into()).unwrap_or_default();
    if fs::create_dir_all(p).is_ok() { 1 } else { 0 }
}

#[no_mangle]
pub extern "system" fn Java_com_aminsambung_afile_RustBridge_createFile(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
) -> jboolean {
    let p: String = env.get_string(&path).map(|s| s.into()).unwrap_or_default();
    if fs::File::create(p).is_ok() { 1 } else { 0 }
}

#[no_mangle]
pub extern "system" fn Java_com_aminsambung_afile_RustBridge_renamePath(
    mut env: JNIEnv,
    _class: JClass,
    old_path: JString,
    new_path: JString,
) -> jboolean {
    let old_p: String = env.get_string(&old_path).map(|s| s.into()).unwrap_or_default();
    let new_p: String = env.get_string(&new_path).map(|s| s.into()).unwrap_or_default();
    if fs::rename(old_p, new_p).is_ok() { 1 } else { 0 }
}

#[no_mangle]
pub extern "system" fn Java_com_aminsambung_afile_RustBridge_deletePath(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
) -> jboolean {
    let p: String = env.get_string(&path).map(|s| s.into()).unwrap_or_default();
    let path_obj = Path::new(&p);
    let ok = if path_obj.is_dir() {
        fs::remove_dir_all(path_obj).is_ok()
    } else {
        fs::remove_file(path_obj).is_ok()
    };
    if ok { 1 } else { 0 }
}
