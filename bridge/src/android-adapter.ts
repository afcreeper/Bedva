import { BridgeAdapter, BridgeOperation, Capability, GameInfo } from "./contracts";

/** Native Android methods exposed to the TypeScript runtime by the app host. */
export interface AndroidNativeHost {
  getMinecraftVersion(): Promise<string | null>;
  openResourcePack(contentUri: string): Promise<{ status: "handoff_started" }>;
}

/** TypeScript adapter; Android framework calls are performed by the Kotlin host. */
export class AndroidBridgeAdapter implements BridgeAdapter {
  readonly platform = "android" as const;
  private minecraftVersion: string | null = null;

  constructor(private readonly host: AndroidNativeHost) {}

  async initialize(): Promise<void> {
    this.minecraftVersion = await this.host.getMinecraftVersion();
    if (!this.minecraftVersion) throw new Error("Minecraft: Bedrock Edition is not installed.");
  }

  async getGameInfo(): Promise<GameInfo> {
    if (!this.minecraftVersion) throw new Error("Android bridge has not been initialized.");
    return { edition: "bedrock", version: this.minecraftVersion, platform: "android" };
  }

  async getCapabilities(): Promise<Capability[]> {
    return this.minecraftVersion ? ["packages.import_handoff"] : [];
  }

  async execute(operation: BridgeOperation): Promise<unknown> {
    if (operation.type !== "packages.importResourcePack") {
      throw new Error(`Android adapter does not implement "${operation.type}" yet.`);
    }
    return this.host.openResourcePack(operation.contentUri);
  }
}
