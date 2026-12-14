use crate::error::{NectarError, Result};
use mdns_sd::{ServiceDaemon, ServiceEvent, ServiceInfo};
use std::collections::HashMap;
use std::net::IpAddr;

/// RFC 6763 compliant service type matching QUIC over UDP.
pub const SERVICE_TYPE: &str = "_nectarcast._udp.local.";

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DiscoveredPeer {
    pub device_id: String,
    pub display_name: String,
    pub addresses: Vec<IpAddr>,
    pub quic_port: u16,
    pub protocol_version: u8,
    pub capabilities: Vec<String>,
}

pub struct MdnsDiscovery {
    daemon: ServiceDaemon,
    registered_fullname: Option<String>,
}

impl MdnsDiscovery {
    pub fn new() -> Result<Self> {
        let daemon = ServiceDaemon::new()
            .map_err(|e| NectarError::Discovery(format!("mdns daemon init failed: {e}")))?;
        Ok(Self {
            daemon,
            registered_fullname: None,
        })
    }

    /// Advertise this NectarCast v2 QUIC endpoint via pure-Rust mDNS (no external avahi binary).
    pub fn advertise(
        &mut self,
        device_id: &str,
        display_name: &str,
        quic_port: u16,
        capabilities: &[&str],
    ) -> Result<()> {
        let host_label = format!("nectar-{}.local.", &device_id[..device_id.len().min(12)]);
        let instance_name = format!("nectarcast-{}", &device_id[..device_id.len().min(12)]);

        let mut props = HashMap::new();
        props.insert("v".to_string(), "2".to_string());
        props.insert("id".to_string(), device_id.to_string());
        props.insert("name".to_string(), display_name.to_string());
        props.insert("caps".to_string(), capabilities.join(","));

        let info = ServiceInfo::new(
            SERVICE_TYPE,
            &instance_name,
            &host_label,
            "",
            quic_port,
            Some(props),
        )
        .map_err(|e| NectarError::Discovery(format!("mdns ServiceInfo failed: {e}")))?
        .enable_addr_auto();

        let fullname = info.get_fullname().to_string();
        self.daemon
            .register(info)
            .map_err(|e| NectarError::Discovery(format!("mdns register failed: {e}")))?;
        self.registered_fullname = Some(fullname);
        Ok(())
    }

    /// Start browsing for NectarCast v2 peers on the local network.
    pub fn browse(&self) -> Result<mdns_sd::Receiver<ServiceEvent>> {
        self.daemon
            .browse(SERVICE_TYPE)
            .map_err(|e| NectarError::Discovery(format!("mdns browse failed: {e}")))
    }

    pub fn parse_resolved(info: &ServiceInfo) -> Option<DiscoveredPeer> {
        let props = info.get_properties();
        let device_id = props.get_property_val_str("id")?.trim().to_string();
        if device_id.len() < 16 {
            return None;
        }
        let display_name = props
            .get_property_val_str("name")
            .unwrap_or("NectarCast Device")
            .to_string();
        let protocol_version = props
            .get_property_val_str("v")
            .and_then(|v| v.parse::<u8>().ok())
            .unwrap_or(1);
        let capabilities = props
            .get_property_val_str("caps")
            .map(|c| {
                c.split(',')
                    .map(|s| s.trim().to_string())
                    .filter(|s| !s.is_empty())
                    .collect()
            })
            .unwrap_or_default();
        let addresses: Vec<IpAddr> = info.get_addresses().iter().copied().collect();

        Some(DiscoveredPeer {
            device_id,
            display_name,
            addresses,
            quic_port: info.get_port(),
            protocol_version,
            capabilities,
        })
    }
}

impl Drop for MdnsDiscovery {
    fn drop(&mut self) {
        if let Some(fullname) = self.registered_fullname.take() {
            let _ = self.daemon.unregister(&fullname);
        }
        let _ = self.daemon.shutdown();
    }
}
