import {
  BridgeAdapter,
  BridgeOperation,
  Capability,
  GameInfo,
  Platform,
} from "./contracts";

/**
 * Test-only adapter. It records calls but does not communicate with Minecraft.
 * Keep it out of production builds.
 */
export class MockBridgeAdapter implements BridgeAdapter {
  readonly platform: Platform = "test";
  readonly executedOperations: BridgeOperation[] = [];

  constructor(
    private readonly supportedCapabilities: Capability[] = [],
    private readonly game: GameInfo = {
      edition: "bedrock",
      version: "mock-1.0",
      platform: "test",
    },
  ) {}

  async initialize(): Promise<void> {
    // No external process is contacted by the mock adapter.
  }

  async getGameInfo(): Promise<GameInfo> {
    return { ...this.game };
  }

  async getCapabilities(): Promise<Capability[]> {
    return [...this.supportedCapabilities];
  }

  async execute(operation: BridgeOperation): Promise<{ accepted: true }> {
    this.executedOperations.push(operation);
    return { accepted: true };
  }
}
