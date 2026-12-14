use crate::clock::{now_monotonic_us, ClockSample};
use crate::identity::DeviceIdentity;
use crate::wire::{FramePayload, NectarFrame};
use std::ffi::{CStr, CString};
use std::os::raw::c_char;
use std::slice;

/// Free a C string allocated by `nectar_*` FFI functions.
///
/// # Safety
/// `ptr` must be null or a pointer previously returned by a `nectar_*` function.
#[no_mangle]
pub unsafe extern "C" fn nectar_free_string(ptr: *mut c_char) {
    if !ptr.is_null() {
        drop(unsafe { CString::from_raw(ptr) });
    }
}

/// Returns monotonic microseconds for clock synchronization.
#[no_mangle]
pub extern "C" fn nectar_monotonic_us() -> u64 {
    now_monotonic_us()
}

/// Generate a new Ed25519 + X25519 DeviceIdentity and return it serialized as JSON.
///
/// # Safety
/// `display_name` must be a valid null-terminated UTF-8 C string (or null for default).
#[no_mangle]
pub unsafe extern "C" fn nectar_generate_identity_json(display_name: *const c_char) -> *mut c_char {
    let name = if display_name.is_null() {
        "NectarCast Device".to_string()
    } else {
        unsafe { CStr::from_ptr(display_name) }
            .to_string_lossy()
            .into_owned()
    };
    let id = DeviceIdentity::generate(name);
    let json = serde_json::json!({
        "deviceId": id.device_id(),
        "displayName": id.display_name,
        "ed25519PubHex": hex::encode(id.ed25519_pub_bytes()),
        "x25519PubHex": hex::encode(id.x25519_pub_bytes()),
        "bundle": id.public_bundle(),
    });
    CString::new(json.to_string())
        .map(CString::into_raw)
        .unwrap_or(std::ptr::null_mut())
}

/// Compute a 4-timestamp NTP/PTP clock sample and return JSON `{rttUs, offsetUs}`.
#[no_mangle]
pub extern "C" fn nectar_clock_compute_sample_json(
    t1_us: u64,
    t2_us: u64,
    t3_us: u64,
    t4_us: u64,
) -> *mut c_char {
    let sample = ClockSample::from_timestamps(t1_us, t2_us, t3_us, t4_us);
    let json = serde_json::json!({
        "rttUs": sample.rtt_us,
        "offsetUs": sample.offset_us,
    });
    CString::new(json.to_string())
        .map(CString::into_raw)
        .unwrap_or(std::ptr::null_mut())
}

/// Decode a CBOR NectarFrame into JSON, returning null on invalid input.
///
/// # Safety
/// `data` must point to `len` readable bytes.
#[no_mangle]
pub unsafe extern "C" fn nectar_decode_frame_json(data: *const u8, len: usize) -> *mut c_char {
    if data.is_null() || len == 0 {
        return std::ptr::null_mut();
    }
    let bytes = unsafe { slice::from_raw_parts(data, len) };
    let Ok(frame) = NectarFrame::decode_cbor(bytes) else {
        return std::ptr::null_mut();
    };
    let Ok(json) = serde_json::to_string(&frame) else {
        return std::ptr::null_mut();
    };
    CString::new(json)
        .map(CString::into_raw)
        .unwrap_or(std::ptr::null_mut())
}

/// Encode a JSON FramePayload into CBOR, returning null on error.
///
/// # Safety
/// `payload_json` must be a valid null-terminated UTF-8 JSON string and `out_len` must be non-null.
#[no_mangle]
pub unsafe extern "C" fn nectar_encode_frame_cbor(
    epoch: u64,
    seq: u64,
    payload_json: *const c_char,
    out_len: *mut usize,
) -> *mut u8 {
    if payload_json.is_null() || out_len.is_null() {
        return std::ptr::null_mut();
    }
    let Ok(json_str) = (unsafe { CStr::from_ptr(payload_json) }).to_str() else {
        return std::ptr::null_mut();
    };
    let Ok(payload) = serde_json::from_str::<FramePayload>(json_str) else {
        return std::ptr::null_mut();
    };
    let Ok(mut encoded) = NectarFrame::new(epoch, seq, payload).encode_cbor() else {
        return std::ptr::null_mut();
    };
    let len = encoded.len();
    encoded.shrink_to_fit();
    let ptr = encoded.as_mut_ptr();
    std::mem::forget(encoded);
    unsafe {
        *out_len = len;
    }
    ptr
}

/// Free a byte buffer allocated by `nectar_encode_frame_cbor`.
///
/// # Safety
/// `ptr` and `len` must match the buffer returned by `nectar_encode_frame_cbor`.
#[no_mangle]
pub unsafe extern "C" fn nectar_free_bytes(ptr: *mut u8, len: usize) {
    if !ptr.is_null() && len > 0 {
        drop(unsafe { Vec::from_raw_parts(ptr, len, len) });
    }
}

#[cfg(feature = "android-jni")]
pub mod android_jni {
    use super::*;
    use crate::pairing::Spake2Pairing;
    use jni::objects::{JByteArray, JClass, JString};
    use jni::sys::{jbyteArray, jlong, jstring};
    use jni::JNIEnv;

    #[no_mangle]
    pub extern "system" fn Java_com_cadence_music_nectar_NectarCoreJni_nativeMonotonicUs(
        _env: JNIEnv,
        _class: JClass,
    ) -> jlong {
        now_monotonic_us() as jlong
    }

    #[no_mangle]
    pub extern "system" fn Java_com_cadence_music_nectar_NectarCoreJni_nativeGenerateIdentity(
        mut env: JNIEnv,
        _class: JClass,
        display_name: JString,
    ) -> jstring {
        let name: String = env
            .get_string(&display_name)
            .map(|s| s.into())
            .unwrap_or_else(|_| "Cadence Android".to_string());
        let id = DeviceIdentity::generate(name);
        let json = serde_json::json!({
            "deviceId": id.device_id(),
            "displayName": id.display_name,
            "ed25519PubHex": hex::encode(id.ed25519_pub_bytes()),
            "x25519PubHex": hex::encode(id.x25519_pub_bytes()),
            "bundle": id.public_bundle(),
        });
        env.new_string(json.to_string())
            .map(|s| s.into_raw())
            .unwrap_or(std::ptr::null_mut())
    }

    #[no_mangle]
    pub extern "system" fn Java_com_cadence_music_nectar_NectarCoreJni_nativeClockComputeSample(
        env: JNIEnv,
        _class: JClass,
        t1_us: jlong,
        t2_us: jlong,
        t3_us: jlong,
        t4_us: jlong,
    ) -> jstring {
        let sample = ClockSample::from_timestamps(
            t1_us.max(0) as u64,
            t2_us.max(0) as u64,
            t3_us.max(0) as u64,
            t4_us.max(0) as u64,
        );
        let json = serde_json::json!({
            "rttUs": sample.rtt_us,
            "offsetUs": sample.offset_us,
        });
        env.new_string(json.to_string())
            .map(|s| s.into_raw())
            .unwrap_or(std::ptr::null_mut())
    }

    #[no_mangle]
    pub extern "system" fn Java_com_cadence_music_nectar_NectarCoreJni_nativeEncodeFrame(
        mut env: JNIEnv,
        _class: JClass,
        epoch: jlong,
        seq: jlong,
        payload_json: JString,
    ) -> jbyteArray {
        let Ok(json_str) = env.get_string(&payload_json).map(String::from) else {
            return std::ptr::null_mut();
        };
        let Ok(payload) = serde_json::from_str::<FramePayload>(&json_str) else {
            return std::ptr::null_mut();
        };
        let Ok(cbor) =
            NectarFrame::new(epoch.max(0) as u64, seq.max(0) as u64, payload).encode_cbor()
        else {
            return std::ptr::null_mut();
        };
        env.byte_array_from_slice(&cbor)
            .map(|arr| arr.into_raw())
            .unwrap_or(std::ptr::null_mut())
    }

    #[no_mangle]
    pub extern "system" fn Java_com_cadence_music_nectar_NectarCoreJni_nativeDecodeFrame(
        env: JNIEnv,
        _class: JClass,
        cbor_bytes: JByteArray,
    ) -> jstring {
        let Ok(bytes) = env.convert_byte_array(&cbor_bytes) else {
            return std::ptr::null_mut();
        };
        let Ok(frame) = NectarFrame::decode_cbor(&bytes) else {
            return std::ptr::null_mut();
        };
        let Ok(json) = serde_json::to_string(&frame) else {
            return std::ptr::null_mut();
        };
        env.new_string(json)
            .map(|s| s.into_raw())
            .unwrap_or(std::ptr::null_mut())
    }

    #[no_mangle]
    pub extern "system" fn Java_com_cadence_music_nectar_NectarCoreJni_nativeSpake2DeriveSas(
        mut env: JNIEnv,
        _class: JClass,
        pin: JString,
        is_initiator: jni::sys::jboolean,
        peer_msg: JByteArray,
    ) -> jstring {
        let Ok(pin_str) = env.get_string(&pin).map(String::from) else {
            return std::ptr::null_mut();
        };
        let Ok(peer_bytes) = env.convert_byte_array(&peer_msg) else {
            return std::ptr::null_mut();
        };
        let (state, out_msg) = if is_initiator != 0 {
            Spake2Pairing::start_initiator(&pin_str)
        } else {
            Spake2Pairing::start_responder(&pin_str)
        };
        let Ok(outcome) = state.finish(&peer_bytes) else {
            return std::ptr::null_mut();
        };
        let json = serde_json::json!({
            "sasCode": outcome.sas_code,
            "outboundMsgHex": hex::encode(out_msg),
        });
        env.new_string(json.to_string())
            .map(|s| s.into_raw())
            .unwrap_or(std::ptr::null_mut())
    }
}
