export interface PaneContext {
  machine: string;
  project: { name: string; path: string };
  session: string | null;
}

export type PaneEvent =
  | ({ type: "hello" } & PaneContext)
  | { started: number; state: "started"; type: "recording" }
  | { seconds: number; started: number; state: "stopped"; type: "recording" }
  | { started: number; state: "cancelled"; type: "recording" }
  | { state: "cleared" | "sent" | "started"; type: "writing" }
  | { folders: string[]; type: "changed" }
  | { args: unknown; at: number; id: string; name: string; state: "started"; type: "tool" }
  | { at: number; id: string; isError: boolean; state: "ended"; type: "tool" }
  | { key: string; type: "removed" };

export const desktop: {
  readonly context: PaneContext | null;
  ready(): Promise<PaneContext>;
  on<Type extends PaneEvent["type"]>(
    type: Type,
    handler: (event: Extract<PaneEvent, { type: Type }>) => void,
  ): () => void;
  attach(key: string, name: string, text: string): void;
  detach(key: string): void;
  api<T>(method: string, path: string, body?: unknown): Promise<T>;
  project<T>(method: string, path: string, body?: unknown): Promise<T>;
  fileAddress(path: string): string;
  file(path: string): Promise<Response>;
};
