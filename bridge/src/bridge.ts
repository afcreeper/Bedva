import {
  BridgeAdapter,
  BridgeErrorCode,
  BridgeOperation,
  BridgeSnapshot,
  Capability,
} from "./contracts";

const REQUIRED_CAPABILITY: Record<BridgeOperation["type"], Capability> = {
  "ui.openScreen": "ui.custom_screens",
  "ui.registerMainMenuItem": "ui.main_menu_extension",
  "ui.customizeOreUI": "ui.oreui_customization",
  "resourcePacks.switchMidGame": "resource_packs.mid_game_switch",
};

export class BridgeError extends Error {
  constructor(
    public readonly code: BridgeErrorCode,
    message: string,
    public readonly cause?: unknown,
  ) {
    super(message);
    this.name = "BridgeError";
  }
}

/**
 * Platform-neutral CBLoader bridge core.
 *
 * This class does not attach to Minecraft by itself. A real Android or Windows
 * adapter must implement BridgeAdapter using a verified integration method.
 */
export class MinecraftBridge {
  private ready = false;
  private game: BridgeSnapshot["game"] | null = null;
  private capabilities = new Set<Capability>();

  constructor(private readonly adapter: BridgeAdapter) {}

  async initialize(): Promise<BridgeSnapshot> {
    try {
      await this.adapter.initialize();
      const [game, capabilities] = await Promise.all([
        this.adapter.getGameInfo(),
        this.adapter.getCapabilities(),
      ]);

      if (game.edition !== "bedrock") {
        throw new BridgeError(
          "ADAPTER_ERROR",
          "The connected game is not Minecraft: Bedrock Edition.",
        );
      }

      this.game = game;
      this.capabilities = new Set(capabilities);
      this.ready = true;
      return this.getSnapshot();
    } catch (error) {
      this.ready = false;
      this.game = null;
      this.capabilities.clear();

      if (error instanceof BridgeError) throw error;
      throw new BridgeError(
        "ADAPTER_ERROR",
        "The platform adapter could not initialize.",
        error,
      );
    }
  }

  getSnapshot(): BridgeSnapshot {
    if (!this.ready || !this.game) {
      throw new BridgeError(
        "NOT_INITIALIZED",
        "Initialize the Minecraft bridge before using it.",
      );
    }

    return {
      ready: true,
      game: { ...this.game },
      platform: this.adapter.platform,
      capabilities: [...this.capabilities].sort(),
    };
  }

  async execute(operation: BridgeOperation): Promise<unknown> {
    if (!this.ready) {
      throw new BridgeError(
        "NOT_INITIALIZED",
        "Initialize the Minecraft bridge before sending operations.",
      );
    }

    this.validate(operation);

    const required = REQUIRED_CAPABILITY[operation.type];
    if (!this.capabilities.has(required)) {
      throw new BridgeError(
        "UNSUPPORTED_CAPABILITY",
        `This platform adapter does not support "${required}".`,
      );
    }

    try {
      return await this.adapter.execute(operation);
    } catch (error) {
      throw new BridgeError(
        "ADAPTER_ERROR",
        `The platform adapter failed to execute "${operation.type}".`,
        error,
      );
    }
  }

  private validate(operation: BridgeOperation): void {
    const nonEmpty = (value: string) =>
      typeof value === "string" && value.trim().length > 0;

    switch (operation.type) {
      case "ui.openScreen":
        if (!nonEmpty(operation.screenId)) break;
        return;
      case "ui.registerMainMenuItem":
        if (
          nonEmpty(operation.id) &&
          nonEmpty(operation.label) &&
          nonEmpty(operation.screenId)
        ) return;
        break;
      case "ui.customizeOreUI":
        if (
          ["inventory", "settings", "pause", "main_menu"].includes(operation.target) &&
          nonEmpty(operation.themeId)
        ) return;
        break;
      case "resourcePacks.switchMidGame":
        if (!nonEmpty(operation.packId)) break;
        return;
      default: {
        const exhaustive: never = operation;
        throw new BridgeError(
          "INVALID_REQUEST",
          `Unknown bridge operation: ${String(exhaustive)}`,
        );
      }
    }

    throw new BridgeError(
      "INVALID_REQUEST",
      `Invalid payload for bridge operation "${operation.type}".`,
    );
  }
}
