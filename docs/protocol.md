# InnerCom LAN Protocol — version 1

This document is the contract between InnerCom implementations on any platform
(Android, desktop, iOS, browser bridges). The reference implementation lives in
`core/src/main/kotlin/com/innercom/core/protocol`. Any change to the wire format
requires updating this document and, if not backwards compatible, the protocol version.

Values marked *(tunable)* are defaults: each device may change them in its network settings
(`NetworkSettings` in the reference implementation). Everything else is fixed wire format.

| Tunable setting              | Default  | Notes                                                       |
|------------------------------|----------|-------------------------------------------------------------|
| UDP port                     | 47820    | Broadcast fallback only works between devices on the same port |
| Announce interval            | 2 s      | Broadcast fallback only                                     |
| Heartbeat interval           | 2 s      |                                                             |
| Peer timeout                 | 6 s      | Should be at least 3× the heartbeat interval of the peers   |
| Control packet repetitions   | 3        | Copies of `TALK_START` / `TALK_END` / `GOODBYE` and mute changes |

## 1. Transport

- All packets are UDP datagrams on the LAN, on a single port for control and audio: **47820** *(tunable)*.
- A device using another port advertises its real port via mDNS and `ANNOUNCE`.
- Maximum datagram size: **1400 bytes** (stays below a typical 1500-byte Ethernet/Wi-Fi MTU).
- The "General" channel is sent as **unicast to every known peer** (more reliable than multicast on home routers).
- All multi-byte integers are **big-endian** (network byte order). Strings are **UTF-8**.

## 2. Discovery

### 2.1 mDNS / DNS-SD (primary)

- Service type: `_innercom._udp`, service port = the device's UDP port.
- Service instance name: free text (usually the device name; may get a suffix on collision).
- TXT records:

| Key    | Value                                                   |
|--------|---------------------------------------------------------|
| `id`   | Device id, canonical UUID text (`8-4-4-4-12`, lowercase) |
| `v`    | Protocol version (decimal), currently `1`               |
| `caps` | Capabilities bitmask (decimal), see 3.3                 |

The display name is taken from `ANNOUNCE`, not from the service instance name.

When a device finds a new peer through mDNS, it sends its own `ANNOUNCE` to that peer by unicast,
so the peer learns its name and both sides prove unicast reachability.

### 2.2 Broadcast fallback

Because blocked multicast cannot be detected reliably, every device **always** broadcasts `ANNOUNCE`
to `255.255.255.255` and to each local subnet broadcast address, on its configured port, every
**2 s** *(tunable)*. A device that receives an `ANNOUNCE` from an unknown peer replies with its own
`ANNOUNCE` by unicast.

## 3. Packet format

### 3.1 Header (22 bytes, all packets)

| Offset | Size | Field     | Description                                                   |
|--------|------|-----------|---------------------------------------------------------------|
| 0      | 2    | magic     | `0x49 0x43` (ASCII `IC`)                                      |
| 2      | 1    | version   | `1`                                                           |
| 3      | 1    | type      | Packet type, see 3.2                                          |
| 4      | 1    | flags     | Must be `0` in version 1. Reserved for encryption / PIN channels |
| 5      | 1    | reserved  | Must be written as `0` and ignored on read                    |
| 6      | 16   | senderId  | Sender's device id (UUID, 128 bits, most significant first)   |

### 3.2 Packet types

| Code | Name         | Payload                                                          |
|------|--------------|------------------------------------------------------------------|
| 1    | `ANNOUNCE`   | caps `u8`, port `u16`, nameLength `u8` (1–64), name (UTF-8)      |
| 2    | `HEARTBEAT`  | none                                                             |
| 3    | `TALK_START` | talkId `u32`, scope `u8` (`0` = General, `1` = Direct)           |
| 4    | `AUDIO`      | talkId `u32`, frameIndex `u32`, frameLength `u16` (1–1275), Opus frame |
| 5    | `TALK_END`   | talkId `u32`                                                     |
| 6    | `GOODBYE`    | none                                                             |

### 3.3 Capabilities bitmask

| Bit | Meaning      |
|-----|--------------|
| 0   | Can transmit |
| 1   | Can receive  |
| 2   | Muted (`ANNOUNCE` only) |

Unknown bits must be ignored. A receive-only device (e.g. a TV without a microphone) announces `0b10`.

Bit 2 is runtime presence, not a capability: it is set in `ANNOUNCE` while the user has muted the app and is
never put in the mDNS `caps` TXT key (which only changes when the service is re-registered).

## 4. Behaviour

- **Liveness:** every device sends `HEARTBEAT` to each known peer every **2 s** *(tunable)*. Any valid
  packet from a peer refreshes it; a peer is considered gone after **6 s** *(tunable)* without packets.
- **Leaving:** a device that stops (e.g. switched off by the user) sends `GOODBYE` **3 times** *(tunable)*
  by broadcast and to each known peer; receivers drop the sender at once. It is best effort: devices that
  vanish without it still expire through the timeout. Older receivers drop it as an unknown type.
- **Peer status:** *connecting* (discovered less than one timeout ago, nothing heard yet), *reachable*
  (packet received within the timeout), *unreachable* (still advertised via mDNS but silent) and
  *incompatible* (different protocol version). Silent peers no longer advertised via mDNS are removed.
- **Reachability / AP isolation:** if a peer is visible via mDNS but no unicast packet from it arrives
  within the timeout, the network is likely isolating clients; the UI must warn the user.
- Packets from senders that never sent an `ANNOUNCE` are ignored (their name and port are unknown).
- **Transmission:** a transmission starts with `TALK_START`, carries `AUDIO` frames and ends with `TALK_END`.
  `TALK_START` and `TALK_END` are sent **3 times** *(tunable)* (UDP may lose packets); receivers deduplicate by
  (`senderId`, `talkId`). `talkId` is random per transmission.
- **Direct talk:** `scope = Direct` packets are sent only to the selected peer.
- **Loss handling:** `frameIndex` starts at 0 per transmission and increments by 1 per frame (wrapping at 2³²).
  Receivers use it for ordering and to run Opus packet-loss concealment on gaps.
- If `AUDIO` arrives without a known `TALK_START`, the receiver treats it as an implicit start.
- **Half-duplex:** a receiver plays one transmission at a time; packets of other speakers are ignored
  until the current transmission ends. Repeated control packets of a finished transmission are ignored.
  A device does not play anything while it is transmitting itself.
- **Mute:** a muted device ignores all incoming transmissions. A device in a phone or VoIP call announces itself
  as muted for the duration of the call. When the muted state changes, the device
  immediately sends `ANNOUNCE` by broadcast and by unicast to every known peer instead of waiting for the next
  periodic announce. Senders must not send `TALK_START`/`AUDIO`/`TALK_END` to peers announced as muted.
- **Floor control (UI policy, not enforced by the protocol):** a device should not start a transmission while it
  is playing one from another peer.
- A transmission without `TALK_END` ends after **500 ms** *(tunable, receiver-side)* without packets.
- Receivers buffer **60 ms** *(tunable, receiver-side)* before playing, to absorb network jitter.
  Playout delay, stream timeout, bitrate and expected loss are local choices and do not affect interoperability.

## 5. Audio

- Codec: **Opus**, 48 kHz, mono, **20 ms frames** (960 samples), VOIP application mode.
- One Opus frame per `AUDIO` packet.

## 6. Compatibility rules

- Receivers silently drop packets with a wrong magic, a different version, an unknown type,
  or non-zero flags they do not understand.
- Receivers must **ignore trailing bytes** after the known payload; future minor revisions may
  append fields without changing the version.
- Breaking changes increment `version`; devices only talk to peers with the same version and should
  show an "update required" hint when they see a peer with another version.
