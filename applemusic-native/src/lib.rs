mod decrypt;

use std::panic::{catch_unwind, AssertUnwindSafe};

use jni::{
    objects::{JByteArray, JObject, JString},
    sys::{jboolean, jbyteArray, jlong},
    JNIEnv,
};

use decrypt::{Mp4Decryptor, ENHANCED_HLS_PREFETCH_KEY};

struct DecoderSession {
    decryptor: Mp4Decryptor,
    template: Option<temari::Template>,
}

fn throw<'local>(env: &mut JNIEnv<'local>, message: &str) {
    let _ = env.throw_new("java/lang/IllegalStateException", message);
}

#[no_mangle]
pub extern "system" fn Java_com_cadence_music_applemusic_NativeAppleMusicDecoder_nativeCreate<'local>(
    mut env: JNIEnv<'local>,
    _this: JObject<'local>,
    context_json: JString<'local>,
    fixed_prefetch: jboolean,
    enhanced_hls: jboolean,
) -> jlong {
    let result = catch_unwind(AssertUnwindSafe(|| -> Result<*mut DecoderSession, String> {
        let context_raw: String = env
            .get_string(&context_json)
            .map_err(|_| "Unable to read FairPlay context".to_string())?
            .into();
        let (template, decryptor) = if fixed_prefetch != 0 {
            if !context_raw.is_empty() {
                return Err("A fixed-prefetch stream must not also provide a Temari context".into());
            }
            let decryptor = Mp4Decryptor::new(
                Some(ENHANCED_HLS_PREFETCH_KEY.to_vec()),
                None,
                enhanced_hls != 0,
                false,
                false,
                false,
            )
            .map_err(str::to_string)?
            .ok_or_else(|| "Native decoder did not initialize".to_string())?;
            (None, decryptor)
        } else {
            if context_raw.is_empty() {
                return Err("FairPlay context is required".into());
            }
            let template = temari::template_from_json(&context_raw)
                .map_err(|_| "Wrapper returned an invalid Temari context".to_string())?;
            let decryptor = Mp4Decryptor::new(None, None, enhanced_hls != 0, true, false, false)
                .map_err(str::to_string)?
                .ok_or_else(|| "Native decoder did not initialize".to_string())?;
            (Some(template), decryptor)
        };
        Ok(Box::into_raw(Box::new(DecoderSession { decryptor, template })))
    }));

    match result {
        Ok(Ok(pointer)) => pointer as jlong,
        Ok(Err(message)) => {
            throw(&mut env, &message);
            0
        }
        Err(_) => {
            throw(&mut env, "Native FairPlay decoder failed");
            0
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_cadence_music_applemusic_NativeAppleMusicDecoder_nativeProcess<'local>(
    mut env: JNIEnv<'local>,
    _this: JObject<'local>,
    handle: jlong,
    input: JByteArray<'local>,
) -> jbyteArray {
    if handle == 0 {
        throw(&mut env, "Native FairPlay decoder is not initialized");
        return std::ptr::null_mut();
    }

    let result = catch_unwind(AssertUnwindSafe(|| -> Result<Vec<u8>, String> {
        let mut bytes = env
            .convert_byte_array(&input)
            .map_err(|_| "Unable to read media fragment".to_string())?;
        let session = unsafe { &mut *(handle as *mut DecoderSession) };
        session
            .decryptor
            .decrypt_part_with_temari(&mut bytes, session.template.as_ref())
            .map_err(str::to_string)?;
        Ok(bytes)
    }));

    match result {
        Ok(Ok(bytes)) => match env.byte_array_from_slice(&bytes) {
            Ok(array) => array.into_raw(),
            Err(_) => {
                throw(&mut env, "Unable to return decrypted media fragment");
                std::ptr::null_mut()
            }
        },
        Ok(Err(message)) => {
            throw(&mut env, &message);
            std::ptr::null_mut()
        }
        Err(_) => {
            throw(&mut env, "Native FairPlay fragment processing failed");
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_cadence_music_applemusic_NativeAppleMusicDecoder_nativeRelease(
    _env: JNIEnv<'_>,
    _this: JObject<'_>,
    handle: jlong,
) {
    if handle != 0 {
        unsafe { drop(Box::from_raw(handle as *mut DecoderSession)); }
    }
}
