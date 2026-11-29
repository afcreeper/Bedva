export type Platform = "android" | "windows" | "test" | "unknown";

export type Capability =
  | "ui.custom_screens"
  | "ui.main_menu_extension"
  | "ui.oreui_customization"
  | "resource_packs.mid_game_switch"
  | "packages.import_handoff";

export interface GameInfo {
  edition: "bedrock";
  version: string;
  platform: Platform;
  build?: string;
}

export type BridgeOperation =
  | { type: "ui.openScreen"; screenId: string }
  | { type: "ui.registerMainMenuItem"; id: string; label: string; screenId: string }
  | { type: "ui.customizeOreUI"; target: "inventory" | "settings" | "pause" | "main_menu"; themeId: string }
  | { type: "resourcePacks.switchMidGame"; packId: string }
  | { type: "packages.importResourcePack"; contentUri: string; fileName: string };

export interface BridgeAdapter {
  readonly platform: Platform;
  initialize(): Promise<void>;
  getGameInfo(): Promise<GameInfo>;
  getCapabilities(): Promise<Capability[]>;
  execute(operation: BridgeOperation): Promise<unknown>;
}

export interface BridgeSnapshot {
  ready: boolean;
  game: GameInfo;
  platform: Platform;
  capabilities: Capability[];
}

export type BridgeErrorCode =
  | "NOT_INITIALIZED"
  | "UNSUPPORTED_CAPABILITY"
  | "INVALID_REQUEST"
  | "ADAPTER_ERROR";
