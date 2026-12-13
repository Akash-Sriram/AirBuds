package org.airbridge.tws;

import java.util.Arrays;

public class RealmeProtocol {
    private static int seq = 0;
    private static final char[] HEX_ARRAY = "0123456789ABCDEF".toCharArray();

    // Opcodes
    public static final int OP_HANDSHAKE = 0x00; // Cmd 0x0100
    public static final int OP_BATTERY = 0x06; // Cmd 0x0106 — battery & charging query
    public static final int OP_ANC_STATE = 0x0C;
    public static final int OP_ANC_SET = 0x04;
    public static final int OP_EQ_STATE = 0x0F;
    public static final int OP_EQ_SET = 0x06;
    public static final int OP_CHARGING = 0x09;
    public static final int OP_FEATURES_STATE = 0x0D;
    public static final int OP_FEATURES_SET = 0x03;
    public static final int OP_DYNAMIC_BASS = 0x24;

    public static final int OP_WEAR = 0x09;
    public static final int OP_CODEC = 0x14;
    public static final int OP_RING_BUDS = 0x00; // Cmd 0x0400
    public static final int OP_PROMPT_VOL_QUERY = 0x30; // Cmd 0x0130
    public static final int OP_PROMPT_VOL_SET = 0x27; // Cmd 0x0427
    public static final int OP_REGISTER_NOTIFY = 0x05; // Cmd 0x0205
    public static final int OP_FIT_TEST = 0x05; // Cmd 0x0405
    public static final int OP_PERSONAL_ANC = 0x12; // Cmd 0x0412
    public static final int OP_PERSONAL_ANC_STORED = 0x1A; // Cmd 0x011A
    public static final int OP_HIGH_VOLUME_QUERY = 0x10; // Cmd 0x0110
    public static final int OP_HIGH_VOLUME_SET = 0x07;   // Cmd 0x0407
    public static final int OP_AUTO_POWER_OFF_QUERY = 0x11; // Cmd 0x0111
    public static final int OP_AUTO_POWER_OFF_SET = 0x0A;   // Cmd 0x040A
    public static final int OP_FACTORY_RESET = 0x08;        // Cmd 0x0408
    public static final int OP_HEARING_DETECTION = 0x0E;    // Cmd 0x040E — Golden Sound hearing test and compensation
    public static final int OP_MULTI_CONNECT_INFO = 0x12; // Cmd 0x0112 (action 0x01 / 0x81)
    public static final int OP_OPERATE_MULTI_CONNECT = 0x0B; // Cmd 0x040B — verified realme multi-device operation (01=connect, 02=disconnect, 03=unpair)
    public static final int OP_OPERATE_MULTI_DEVICE = 0x29; // Cmd 0x0429 — secondary multi-device operation fallback

    public static final int OP_FIRMWARE = 0x05; // Cmd 0x0105 — firmware version query
    public static final int OP_KEY_FUNCTION = 0x08; // Legacy alias for OP_KEY_FUNCTION_QUERY
    public static final int OP_KEY_FUNCTION_QUERY = 0x08; // Cmd 0x0108 — key function bindings query
    public static final int OP_KEY_FUNCTION_SET = 0x01; // Cmd 0x0401 — key function bindings set
    public static final int OP_CUSTOM_EQ_LIST = 0x22; // Cmd 0x0122 — list custom presets
    public static final int OP_CUSTOM_EQ_SAVE = 0x18; // Cmd 0x0418 — save/select custom preset
    public static final int OP_SPATIAL_TYPE = 0x2A; // Cmd 0x012A — read spatial mode
    public static final int OP_SPATIAL_TYPE_SET = 0x22; // Cmd 0x0422 — set spatial mode (action=0x04)

    // Feature IDs
    public static final int FEAT_AUTO_ANSWER = 5;
    public static final int FEAT_IN_EAR = 4;
    public static final int FEAT_GAME_MODE = 6;
    public static final int FEAT_VOCAL_ENHANCE = 9;
    public static final int FEAT_GOLDEN_SOUND = 11;
    public static final int FEAT_PERSONAL_ANC = 12;
    public static final int FEAT_HI_RES = 24;
    public static final int FEAT_WIND_NOISE = 26;
    public static final int FEAT_SPATIAL_AUDIO = 27;
    public static final int FEAT_MULTI_DEVICE = 17;
    public static final int FEAT_DYNAMIC_BASS = 29;

    public static final int OP_PREFERRED_DEVICE = 0x32; // Cmd 0x0132 / 0x8132 — preferred device

    public static class DeviceInfo {
        public final String name;
        public final byte[] mac;
        public final int deviceType; // 0 = Phone, 1 = PC/Laptop, 2 = Tablet/Pad
        public final int connState;
        public final int activeState;
        public final boolean isConnected;
        public final boolean isAudioActive;
        public final boolean isCurrent;
        public final boolean isPriority;
        public final boolean isActive;

        public DeviceInfo(String name, byte[] mac, int deviceType, int connState, int activeState, boolean isAudioActive) {
            this.name = name;
            this.mac = mac;
            this.connState = connState;
            this.activeState = activeState;
            this.isConnected = (connState > 0);
            this.isCurrent = (activeState & 0x01) != 0;
            this.isPriority = (activeState & 0x02) != 0;
            this.isAudioActive = isAudioActive;
            int typeFromFlags = (activeState >> 3) & 0x07;
            this.deviceType = (typeFromFlags > 0) ? typeFromFlags : deviceType;
            this.isActive = isAudioActive;
        }

        public DeviceInfo(String name, byte[] mac, int deviceType, int connState, int activeState) {
            this(name, mac, deviceType, connState, activeState, false);
        }

        public DeviceInfo(String name, byte[] mac, int connState, int activeState) {
            this(name, mac, 0, connState, activeState);
        }

        public String getMacString() {
            if (mac == null || mac.length < 6) return "";
            char[] chars = new char[17];
            for (int i = 0; i < 6; i++) {
                int v = mac[5 - i] & 0xFF;
                chars[i * 3] = HEX_ARRAY[v >>> 4];
                chars[i * 3 + 1] = HEX_ARRAY[v & 0x0F];
                if (i < 5) chars[i * 3 + 2] = ':';
            }
            return new String(chars);
        }
    }

    public interface Listener {
        void onBatteryUpdate(int left, int right, int box);
        void onChargingUpdate(int leftState, int rightState, int boxState);
        void onWearStatusUpdate(int leftStatus, int rightStatus, int boxStatus);
        void onCodecUpdate(int codecId, String codecName);
        void onPromptVolumeUpdate(int volumeLevel);
        void onFitTestResult(int leftStatus, int rightStatus);
        void onPersonalAncResult(int result);
        void onPersonalAncAck(int status);
        void onPersonalAncStoredResult(boolean exists);
        void onAncModeUpdate(int mode); // 1 = Normal, 8 = ANC On, 2 = Transparency
        void onAncLevelUpdate(int level); // 0x10 = Smart, 4 = Max, 3 = Moderate, 2 = Mild
        void onEqPresetUpdate(int preset); // 0 = Original, 1 = Deep Bass, 2 = Serenade, 3 = Clear Bass
        void onFeatureUpdate(int featureId, int value);
        void onConnectedDevicesUpdate(java.util.List<DeviceInfo> devices);
        void onAudioRoutingUpdate(java.util.List<DeviceInfo> routingDevices);
        void onPreferredDeviceUpdate(String mac, boolean isAuto);
        void onDeviceRoutingChanged();
        void onFirmwareUpdate(String version); // parsed from 0x8105
        void onSpatialTypeUpdate(int type); // 0=off, 1=fixed, 2=cinema from 0x812A
        void onAncHoldCycleUpdate(int mask); // bit 0: Off, bit 1: ANC, bit 2: Transparency
        void onKeyFunctionUpdate(int dev, int act, int fn); // dev 1=L/2=R, act 2=Double/3=Triple/4=Hold, fn=actionId
        void onHighVolumeUpdate(boolean enabled);
        void onAutoPowerOffUpdate(int minutes);
        void onRawPacket(String direction, String hex);
    }

    public static byte[] makePacket(int opcode, int action, byte[] payload) {
        int len = payload == null ? 0 : payload.length;
        byte[] p = new byte[len + 9];
        p[0] = (byte) 0xAA;
        p[1] = (byte) (len + 7);
        p[2] = 0x00;
        p[3] = 0x00;
        p[4] = (byte) opcode;
        p[5] = (byte) action;
        p[6] = (byte) (seq++ & 0xFF);
        p[7] = (byte) (len & 0xFF);
        p[8] = (byte) ((len >> 8) & 0xFF);
        if (len > 0) {
            System.arraycopy(payload, 0, p, 9, len);
        }
        return p;
    }

    public static String toHex(byte[] data, int len) {
        if (data == null || len <= 0) return "";
        char[] hexChars = new char[len * 3 - 1];
        for (int i = 0; i < len; i++) {
            int v = data[i] & 0xFF;
            hexChars[i * 3] = HEX_ARRAY[v >>> 4];
            hexChars[i * 3 + 1] = HEX_ARRAY[v & 0x0F];
            if (i < len - 1) {
                hexChars[i * 3 + 2] = ' ';
            }
        }
        return new String(hexChars);
    }

    public static void parseStream(byte[] packet, int len, Listener listener) {
        if (len < 9 || (packet[0] & 0xFF) != 0xAA) return;

        int headerLen = 9;
        int opcode;
        int action;
        int payloadLen;

        if (len > 9 && (packet[2] & 0xFF) != 0 && packet[3] == 0 && packet[4] == 0) {
            headerLen = 10;
            opcode = packet[5] & 0xFF;
            action = packet[6] & 0xFF;
            payloadLen = (packet[8] & 0xFF) | ((packet[9] & 0xFF) << 8);
        } else {
            opcode = packet[4] & 0xFF;
            action = packet[5] & 0xFF;
            payloadLen = (packet[7] & 0xFF) | ((packet[8] & 0xFF) << 8);
        }

        byte[] payload = new byte[Math.min(payloadLen, len - headerLen)];
        if (payload.length > 0) {
            System.arraycopy(packet, headerLen, payload, 0, payload.length);
        }

        if (listener != null) {
            listener.onRawPacket("RX", toHex(packet, len));
        }

        if (opcode == 0x04 && action == 0x02 && payload.length >= 4 && payload[0] == 0x01) {
            // Air 8 battery notification: 01 <count> [<dev> <val>]...
            parseBatteryTlv(payload, listener);
        } else if (opcode == 0x04 && action == 0x02 && payload.length >= 4 && payload[0] == 0x02) {
            // Air 8 wear/dock notification: 02 <count> [<dev> <status>]...
            parseWearTlv(payload, listener);
        } else if ((opcode == OP_MULTI_CONNECT_INFO || (opcode == 0x04 && payload.length >= 2 && (payload[0] & 0xFF) == 0x06)) && payload.length >= 2) {
            int devCount;
            int idx;
            if (opcode == OP_MULTI_CONNECT_INFO) {
                if ((action & 0xF0) == 0x80) { // Response: 00 <count> ...
                    if (payload[0] != 0 && payload.length < 2) return;
                    devCount = payload[1] & 0xFF;
                    idx = 2;
                } else { // Notification: <count> ...
                    devCount = payload[0] & 0xFF;
                    idx = 1;
                }
            } else {
                // Opcode 0x04 SubType 0x06
                devCount = payload[1] & 0xFF;
                idx = 2;
            }

            java.util.List<DeviceInfo> devList = new java.util.ArrayList<>();
            while (devList.size() < devCount && idx + 10 <= payload.length) {
                byte[] mac = new byte[6];
                System.arraycopy(payload, idx, mac, 0, 6);
                idx += 6;

                int elemLen = payload[idx++] & 0xFF;
                int entryEnd = (elemLen > 0 && idx + elemLen <= payload.length) ? (idx + elemLen) : -1;

                int connState = payload[idx++] & 0xFF;
                int flags = payload[idx++] & 0xFF;
                int nameLen = payload[idx++] & 0xFF;

                String name = "";
                if (nameLen > 0 && idx + nameLen <= payload.length) {
                    try {
                        name = new String(payload, idx, nameLen, "UTF-8").trim().replace("\0", "");
                    } catch (Exception ignored) {
                        name = new String(payload, idx, nameLen).trim().replace("\0", "");
                    }
                    idx += nameLen;
                }
                if (entryEnd > 0 && idx < entryEnd) {
                    idx = entryEnd;
                }
                devList.add(new DeviceInfo(name, mac, (flags >> 3) & 0x07, connState, flags));
            }
            if (listener != null) {
                listener.onConnectedDevicesUpdate(devList);
            }
        } else if (opcode == 0x04 && (action == 0x02 || action == 0x05 || (action & 0xF0) == 0x80) && payload.length >= 2) {
            int subType = payload[0] & 0xFF;
            if (subType == 0x04 && payload.length >= 5) {
                // Fit test result: 04 01 [L_fit] 02 [R_fit]
                int leftFit = payload[2] & 0xFF;
                int rightFit = payload[4] & 0xFF;
                if (listener != null) {
                    listener.onFitTestResult(leftFit, rightFit);
                }
            } else if (subType == 0x0B && payload.length >= 2) {
                // Personalised ANC result: 0B <result>
                int res = payload[1] & 0xFF;
                if (listener != null) {
                    listener.onPersonalAncResult(res);
                }
            } else if (subType == 0x01 && payload.length < 8) {
                // ANC command response or mode event: 01 01 <mode> or 01 02 <level>
                int val = payload[payload.length - 1] & 0xFF;
                int sub = (payload.length >= 3) ? (payload[1] & 0xFF) : 0x01;
                if (listener != null) {
                    if (sub == 0x02) {
                        listener.onAncLevelUpdate(val);
                    } else {
                        listener.onAncModeUpdate(val);
                    }
                }
            } else if (subType == 0x02 && payload.length < 8) {
                // ANC cycle response: 02 02 <mask> or 02 01 <mask>
                int val = payload[payload.length - 1] & 0xFF;
                if (listener != null) {
                    listener.onAncHoldCycleUpdate(val);
                }
            } else if (subType == 0x03 && payload.length >= 2) {
                // ANC mode notification event: 03 <act> <val> or 03 <act> <subType> <val> or 03 <val>
                int val = payload[payload.length - 1] & 0xFF;
                int act = (payload.length >= 3) ? (payload[1] & 0xFF) : 0x01;
                int sub = (payload.length >= 4) ? (payload[2] & 0xFF) : 0x01;
                if (listener != null) {
                    if (act == 0x02 || (act == 0x01 && sub == 0x02 && payload.length == 3)) {
                        listener.onAncHoldCycleUpdate(val);
                    } else if (act == 0x04 || sub == 0x02) {
                        listener.onAncLevelUpdate(val);
                    } else {
                        listener.onAncModeUpdate(val);
                    }
                }
            } else if (subType == 0xF2) {
                // Audio routing handover broadcast from earbuds
                if (listener != null) {
                    listener.onDeviceRoutingChanged();
                }
            }
        } else if (opcode == OP_ANC_STATE && payload.length >= 2) {
            int val = payload[payload.length - 1] & 0xFF;
            int group = (payload.length >= 3) ? (payload[1] & 0xFF) : 0x01;
            int subType = (payload.length >= 4) ? (payload[2] & 0xFF) : 0x01;
            if (listener != null) {
                if (group == 0x02 && (subType == 0x01 || subType == 0x02)) {
                    listener.onAncHoldCycleUpdate(val);
                } else if (subType == 0x02) {
                    listener.onAncLevelUpdate(val);
                } else {
                    listener.onAncModeUpdate(val);
                }
            }
        } else if ((action & 0xF0) == 0x80) {
            if (opcode == OP_KEY_FUNCTION && payload.length >= 2) {
                int count = payload[1] & 0xFF;
                int idx = 2;
                while (idx + 4 <= payload.length) {
                    int dev = payload[idx] & 0xFF;
                    int btn = payload[idx + 1] & 0xFF;
                    int act = payload[idx + 2] & 0xFF;
                    int fn = payload[idx + 3] & 0xFF;
                    if (btn == 0x01) { // Only primary button group (excludes on-call btn 0x06)
                        if (dev == 0x04) { // Both buds
                            if (listener != null) {
                                listener.onKeyFunctionUpdate(1, act, fn);
                                listener.onKeyFunctionUpdate(2, act, fn);
                            }
                        } else if (listener != null) {
                            listener.onKeyFunctionUpdate(dev, act, fn);
                        }
                    }
                    idx += 4;
                }
            } else if (opcode == OP_EQ_STATE && payload.length >= 2) {
                int preset = payload[1] & 0xFF;
                if (listener != null) {
                    listener.onEqPresetUpdate(preset);
                }
            } else if (opcode == OP_BATTERY && payload.length >= 4 && payload[0] == 0x00) {
                // 0x8106 battery query reply: 00 <count> [<dev> <val>]...
                parseBatteryTlv(payload, listener);
            } else if (opcode == OP_WEAR && payload.length >= 4 && payload[0] == 0x00) {
                // 0x8109 wear/dock query reply: 00 <count> [<dev> <status>]...
                parseWearTlv(payload, listener);
            } else if (opcode == OP_CODEC && payload.length >= 1) {
                int codecId = (payload.length >= 2 && payload[0] == 0) ? (payload[1] & 0xFF) : (payload[0] & 0xFF);
                String name = "SBC";
                switch (codecId) {
                    case 8: name = "LHDC 5.0"; break;
                    case 7: name = "LHDC"; break;
                    case 6: name = "aptX Adaptive"; break;
                    case 5: name = "aptX HD"; break;
                    case 4: name = "aptX"; break;
                    case 3: name = "LDAC"; break;
                    case 2: name = "AAC"; break;
                    default: name = "SBC"; break;
                }
                if (listener != null) {
                    listener.onCodecUpdate(codecId, name);
                }
            } else if (opcode == OP_PROMPT_VOL_QUERY && payload.length >= 1) {
                int vol = (payload.length >= 2 && payload[0] == 0) ? (payload[1] & 0xFF) : (payload[0] & 0xFF);
                if (listener != null) {
                    listener.onPromptVolumeUpdate(vol);
                }
            } else if (opcode == OP_PROMPT_VOL_SET && payload.length >= 2) {
                int vol = payload[1] & 0xFF;
                if (listener != null) {
                    listener.onPromptVolumeUpdate(vol);
                }
            } else if (opcode == OP_PERSONAL_ANC && payload.length >= 1) {
                int status = payload[0] & 0xFF;
                if (listener != null) {
                    listener.onPersonalAncAck(status);
                }
            } else if (opcode == OP_PERSONAL_ANC_STORED && payload.length >= 1) {
                boolean exists = ((payload.length >= 2 ? payload[1] : payload[0]) & 0xFF) != 0;
                if (listener != null) {
                    listener.onPersonalAncStoredResult(exists);
                }
            } else if (opcode == OP_FEATURES_STATE && payload.length >= 2) {
                int count = payload[1] & 0xFF;
                for (int i = 0; i < count && (2 + i * 2 + 1) < payload.length; i++) {
                    int featId = payload[2 + i * 2] & 0xFF;
                    int featVal = payload[3 + i * 2] & 0xFF;
                    if (listener != null) {
                        listener.onFeatureUpdate(featId, featVal);
                    }
                }
            } else if (opcode == OP_FIRMWARE && action == 0x81 && payload.length >= 3 && payload[0] == 0) {
                // 0x8105: 00 <count> <text> — version triples "devType,verType,ver,..."
                try {
                    String text = new String(payload, 2, payload.length - 2, "UTF-8");
                    String[] parts = text.split(",");
                    String ver = "";
                    int k = 0;
                    while (k + 2 < parts.length) {
                        if (parts[k + 1].trim().equals("2")) {
                            String candidate = parts[k + 2].trim();
                            if (candidate.contains(".")) {
                                ver = candidate;
                                break;
                            }
                        }
                        k += 3;
                    }
                    if (ver.isEmpty() && parts.length >= 3) {
                        ver = parts[2].trim();
                    }
                    if (!ver.isEmpty() && listener != null) {
                        listener.onFirmwareUpdate(ver);
                    }
                } catch (Exception ignored) {}
            } else if (opcode == OP_SPATIAL_TYPE && payload.length >= 2 && payload[0] == 0) {
                // 0x812A: 00 <type>  0=off, 1=fixed, 2=cinema
                int type = payload[1] & 0xFF;
                if (listener != null) {
                    listener.onSpatialTypeUpdate(type);
                }
            } else if (opcode == OP_PREFERRED_DEVICE && (action & 0xF0) == 0x80 && payload.length >= 2) {
                // 0x8132: 00 02 <00=auto | 01 <MAC 6B>>
                if (payload[0] == 0 && payload.length >= 3) {
                    int mode = payload[2] & 0xFF;
                    boolean isAuto = (mode == 0);
                    String macStr = null;
                    if (!isAuto && payload.length >= 9) {
                        macStr = String.format("%02X:%02X:%02X:%02X:%02X:%02X",
                            payload[3] & 0xFF, payload[4] & 0xFF, payload[5] & 0xFF,
                            payload[6] & 0xFF, payload[7] & 0xFF, payload[8] & 0xFF);
                    }
                    if (listener != null) {
                        listener.onPreferredDeviceUpdate(macStr, isAuto);
                    }
                }
            } else if (opcode == OP_HIGH_VOLUME_QUERY && payload.length >= 1) {
                // 0x8110: [00] [val] -> val 1=boost enabled, 0=boost disabled
                boolean enabled;
                if (payload.length >= 2 && payload[0] == 0) {
                    enabled = (payload[1] & 0xFF) == 1;
                } else {
                    enabled = (payload[0] & 0xFF) == 1;
                }
                if (listener != null) {
                    listener.onHighVolumeUpdate(enabled);
                }
            } else if (opcode == OP_AUTO_POWER_OFF_QUERY && payload.length >= 1) {
                // 0x8111: [00] [minutes] -> minutes: 0=Never, 5, 10, 15, 20, 25, 30
                int minutes;
                if (payload.length >= 2 && payload[0] == 0) {
                    minutes = payload[1] & 0xFF;
                } else {
                    minutes = payload[0] & 0xFF;
                }
                if (listener != null) {
                    listener.onAutoPowerOffUpdate(minutes);
                }
            } else if (opcode == OP_HIGH_VOLUME_SET && payload.length >= 1) {
                android.util.Log.d("RealmeProtocol", "0x8407 High Volume ack status=" + (payload[0] & 0xFF));
            } else if (opcode == OP_AUTO_POWER_OFF_SET && payload.length >= 1) {
                android.util.Log.d("RealmeProtocol", "0x840A Auto Power Off ack status=" + (payload[0] & 0xFF));
            } else if (opcode == OP_OPERATE_MULTI_DEVICE || opcode == 0x0B || opcode == 0x08) {
                // 0x8429 / 0x840B / 0x8408 response to multi-device operation
                // payload[0]: 0x00=success, 0x01=rejected/unsupported, 0x02=failure
                int status = payload.length > 0 ? (payload[0] & 0xFF) : -1;
                android.util.Log.d("RealmeProtocol", String.format("0x84%02X ack status=0x%02X (len=%d)", opcode, status, payload.length));
                if (listener != null) {
                    listener.onDeviceRoutingChanged();
                }
            }
        }
    }

    private static void parseBatteryTlv(byte[] payload, Listener listener) {
        if (listener == null || payload.length < 4) return;
        int count = payload[1] & 0xFF;
        int left = -1, right = -1, box = -1;
        int chgL = -1, chgR = -1, chgB = -1;
        for (int i = 0; i < count && (2 + i * 2 + 1) < payload.length; i++) {
            int dev = payload[2 + i * 2] & 0xFF;
            int raw = payload[2 + i * 2 + 1] & 0xFF;
            int level = raw & 0x7F;
            int chg = (level <= 100 && (raw & 0x80) != 0) ? 1 : 0;
            if (level > 100) level = -1;
            if (dev == 1) {
                left = level;
                chgL = chg;
            } else if (dev == 2) {
                right = level;
                chgR = chg;
            } else if (dev == 3) {
                box = level;
                chgB = chg;
            }
        }
        listener.onBatteryUpdate(left, right, box);
        listener.onChargingUpdate(chgL, chgR, chgB);
    }

    private static void parseWearTlv(byte[] payload, Listener listener) {
        if (listener == null || payload.length < 4) return;
        int count = payload[1] & 0xFF;
        int left = -1, right = -1, box = -1;
        for (int i = 0; i < count && (2 + i * 2 + 1) < payload.length; i++) {
            int dev = payload[2 + i * 2] & 0xFF;
            int st = payload[2 + i * 2 + 1] & 0xFF;
            if (dev == 1) left = st;
            else if (dev == 2) right = st;
            else if (dev == 3) box = st;
        }
        listener.onWearStatusUpdate(left, right, box);
    }

    public static byte[] buildWearQuery() {
        return makePacket(OP_WEAR, 0x01, null);
    }

    public static byte[] buildCodecQuery() {
        return makePacket(OP_CODEC, 0x01, null);
    }

    public static byte[] buildRingBudsCommand(boolean start) {
        return makePacket(OP_RING_BUDS, 0x04, new byte[]{ (byte) (start ? 0x01 : 0x00) });
    }

    public static byte[] buildPromptVolumeQuery() {
        return makePacket(OP_PROMPT_VOL_QUERY, 0x01, null);
    }

    public static byte[] buildPromptVolumeCommand(int level) {
        int l = Math.max(1, Math.min(10, level));
        return makePacket(OP_PROMPT_VOL_SET, 0x04, new byte[]{ (byte) l });
    }

    public static byte[] buildFitTestCommand(boolean start) {
        return makePacket(OP_FIT_TEST, 0x04, new byte[]{ (byte) (start ? 0x01 : 0x00) });
    }

    public static byte[] buildPersonalAncCommand(int action) {
        return makePacket(OP_PERSONAL_ANC, 0x04, new byte[]{ (byte) action });
    }

    public static byte[] buildPersonalAncStoredQuery() {
        return makePacket(OP_PERSONAL_ANC_STORED, 0x01, null);
    }

    public static class HearingEnhanceNode {
        public final int ear;       // 1 = Left, 2 = Right
        public final int freqBand;  // 1 to 6 (1=250Hz, 2=500Hz, 3=1kHz, 4=2kHz, 5=4kHz, 6=8kHz)
        public final int dbValue;   // -55 to +17 dB

        public HearingEnhanceNode(int ear, int freqBand, int dbValue) {
            this.ear = ear;
            this.freqBand = freqBand;
            this.dbValue = dbValue;
        }

        public byte[] toBytes() {
            return new byte[]{ (byte) ear, (byte) freqBand, (byte) dbValue };
        }
    }

    public static byte[] buildPlayHearingTone(int ear, int freqBand, int dbValue) {
        // Cmd 0x040E, payload: [0x03, 0x01, ear, freqBand, dbValue]
        return makePacket(OP_HEARING_DETECTION, 0x04, new byte[]{
            0x03, 0x01, (byte) ear, (byte) freqBand, (byte) dbValue
        });
    }

    public static byte[] buildPauseHearingTone() {
        // Cmd 0x040E, payload: [0x04, 0x00]
        return makePacket(OP_HEARING_DETECTION, 0x04, new byte[]{ 0x04, 0x00 });
    }

    public static byte[] buildStopHearingDetection() {
        // Cmd 0x040E, payload: [0x00]
        return makePacket(OP_HEARING_DETECTION, 0x04, new byte[]{ 0x00 });
    }

    public static byte[] buildCommitHearingProfile(int uniqueId, java.util.List<HearingEnhanceNode> nodes) {
        int count = nodes != null ? nodes.size() : 0;
        byte[] payload = new byte[2 + count * 3 + 4];
        payload[0] = 0x01;
        payload[1] = (byte) (count & 0xFF);
        int idx = 2;
        if (nodes != null) {
            for (HearingEnhanceNode node : nodes) {
                payload[idx++] = (byte) node.ear;
                payload[idx++] = (byte) node.freqBand;
                payload[idx++] = (byte) node.dbValue;
            }
        }
        // Unique ID (big-endian 4 bytes as in realme protocol)
        payload[idx++] = (byte) ((uniqueId >> 24) & 0xFF);
        payload[idx++] = (byte) ((uniqueId >> 16) & 0xFF);
        payload[idx++] = (byte) ((uniqueId >> 8) & 0xFF);
        payload[idx++] = (byte) (uniqueId & 0xFF);
        return makePacket(OP_HEARING_DETECTION, 0x04, payload);
    }
}
