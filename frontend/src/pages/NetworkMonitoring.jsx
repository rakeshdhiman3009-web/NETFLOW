import React, { useState } from "react";
import {
  Globe,
  Server,
  Wifi,
  Database,
  Activity,
  ShieldCheck,
  X,
} from "../components/Icons";
import { useData } from "../contexts/DataContext";
import { Card, Header, Status, Button } from "../components/UI";

export default function NetworkMonitoring() {
  const { liveMetrics, devices, localSystem } = useData();

  // Topology is generated from registered devices; no hard-coded campus devices/statuses.
  const nodes = devices.map((device, index) => ({
    name: device.name,
    type: device.type,
    ip: device.ip,
    x: devices.length === 1 ? 50 : 10 + (index * 80) / (devices.length - 1),
    y: 48 + (index % 2) * 22,
    icon: device.type === "Router" ? Globe : device.type === "Access Point" ? Wifi : Server,
    status: device.status,
  }));

  const [selectedNode, setSelectedNode] = useState(null);

  return (
    <>
      {/* Live Metrics Row */}
      <div className="three-grid">
        <Card>
          <div className="metric">
            <Activity size={18} />
            Live Network Latency
          </div>
          <strong className="big">
            {liveMetrics.latency}
            <small> ms</small>
          </strong>
          <span className="good">Real-time telemetry stream</span>
        </Card>

        <Card>
          <div className="metric">
            <ShieldCheck size={18} />
            Global Packet Loss
          </div>
          <strong className="big">{liveMetrics.packetLoss}</strong>
          <span className="good">Healthy operational bounds</span>
        </Card>

        <Card>
          <div className="metric">
            <Wifi size={18} />
            Reachable Registered Devices
          </div>
          <strong className="big">
            {liveMetrics.interfacesUp}
            <small> / {liveMetrics.totalInterfaces}</small>
          </strong>
          <span className="good">
            {(
              (liveMetrics.interfacesUp / liveMetrics.totalInterfaces) *
              100
            ).toFixed(1)}
            % reachable
          </span>
        </Card>
      </div>

      <div className="three-grid" style={{ marginTop: 16 }}>
        <Card>
          <div className="metric"><Activity size={18} /> Local Computer CPU</div>
          <strong className="big">{localSystem ? `${Number(localSystem.cpuPercent).toFixed(1)}%` : "—"}</strong>
          <span className="good">Measured on {localSystem?.hostname || "backend computer"}</span>
        </Card>
        <Card>
          <div className="metric"><Server size={18} /> Local Computer Memory</div>
          <strong className="big">{localSystem ? `${Number(localSystem.memoryPercent).toFixed(1)}%` : "—"}</strong>
          <span className="good">{localSystem ? `${(Number(localSystem.memoryUsedBytes) / 1073741824).toFixed(1)} / ${(Number(localSystem.memoryTotalBytes) / 1073741824).toFixed(1)} GB used` : "Waiting for telemetry"}</span>
        </Card>
        <Card>
          <div className="metric"><Wifi size={18} /> Actual Host Network Rate</div>
          <strong className="big">{localSystem?.downloadMbps == null ? "—" : `${Number(localSystem.downloadMbps).toFixed(2)} Mbps`}</strong>
          <span className="good">Upload: {localSystem?.uploadMbps == null ? "waiting for second sample" : `${Number(localSystem.uploadMbps).toFixed(2)} Mbps`} · {localSystem?.networkCountersAvailable ? "Windows adapter counters" : "Counters unavailable"}</span>
        </Card>
      </div>

      {/* Interactive Topology Card */}
      <Card className="topology-card">
        <Header
          title="Registered Device Topology"
          subtitle="Live reachability of devices registered in NetFlow"
          action={
            <span className="live">
              <i /> Real-time status
            </span>
          }
        />
        <div className="topology">
          <div className="vline a" />
          <div className="vline b" />

          {nodes.length === 0 && <p style={{ padding: 24, color: "var(--muted)" }}>Add devices with reachable IP addresses to see their live topology here.</p>}
          {nodes.map((node) => {
            const Icon = node.icon;
            // Match with live device if exists
            const matchedDev = devices.find(
              (d) => d.name === node.name || d.ip === node.ip
            );
            const currentStatus = matchedDev ? matchedDev.status : node.status;

            return (
              <div
                key={node.name}
                className="node"
                style={{
                  left: `${node.x}%`,
                  top: `${node.y}%`,
                  cursor: "pointer",
                  border:
                    selectedNode?.name === node.name
                      ? "2px solid var(--primary)"
                      : undefined,
                }}
                onClick={() =>
                  setSelectedNode({ ...node, status: currentStatus })
                }
                title={`Click to inspect ${node.name}`}
              >
                <div className="node-icon">
                  <Icon size={19} />
                </div>
                <b>{node.name}</b>
                <small>{node.ip}</small>
                <Status value={currentStatus} />
              </div>
            );
          })}
        </div>
      </Card>

      {/* Node Inspector Modal */}
      {selectedNode && (
        <div className="modal-bg">
          <div className="modal" style={{ width: "min(480px, 95vw)" }}>
            <div className="modal-head">
              <h2>Node Details: {selectedNode.name}</h2>
              <button
                type="button"
                className="icon-btn"
                onClick={() => setSelectedNode(null)}
              >
                <X size={17} />
              </button>
            </div>

            <div
              style={{
                display: "flex",
                flexDirection: "column",
                gap: "12px",
                marginBottom: "20px",
              }}
            >
              <div
                style={{
                  display: "flex",
                  justifyContent: "space-between",
                  borderBottom: "1px solid var(--border)",
                  paddingBottom: "8px",
                }}
              >
                <span style={{ color: "var(--muted)", fontSize: "12px" }}>
                  Status
                </span>
                <Status value={selectedNode.status} />
              </div>
              <div
                style={{
                  display: "flex",
                  justifyContent: "space-between",
                  borderBottom: "1px solid var(--border)",
                  paddingBottom: "8px",
                }}
              >
                <span style={{ color: "var(--muted)", fontSize: "12px" }}>
                  IP Address
                </span>
                <b className="mono">{selectedNode.ip}</b>
              </div>
              <div
                style={{
                  display: "flex",
                  justifyContent: "space-between",
                  borderBottom: "1px solid var(--border)",
                  paddingBottom: "8px",
                }}
              >
                <span style={{ color: "var(--muted)", fontSize: "12px" }}>
                  Device Type
                </span>
                <b>{selectedNode.type}</b>
              </div>
              <div
                style={{
                  display: "flex",
                  justifyContent: "space-between",
                  borderBottom: "1px solid var(--border)",
                  paddingBottom: "8px",
                }}
              >
                <span style={{ color: "var(--muted)", fontSize: "12px" }}>
                  Round Trip Latency
                </span>
                <b>
                  {selectedNode.status === "Online"
                    ? `${liveMetrics.latency} ms`
                    : "Unreachable"}
                </b>
              </div>
            </div>

            <div className="modal-actions">
              <Button variant="primary" onClick={() => setSelectedNode(null)}>
                Close
              </Button>
            </div>
          </div>
        </div>
      )}
    </>
  );
}

export { NetworkMonitoring, NetworkMonitoring as Network };
