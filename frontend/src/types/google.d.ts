// The part of Google Identity Services that we use.
interface Window {
  google?: {
    accounts: {
      id: {
        initialize(options: {
          client_id: string;
          callback: (response: { credential: string }) => void;
        }): void;
        renderButton(parent: HTMLElement, options: Record<string, string | number>): void;
      };
    };
  };
}
