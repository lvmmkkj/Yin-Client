import type { InstanceView } from "../bridge";

/** Desenhos próprios que lembram cada loader: bloco de grama, bigorna, tecido, raposa e retalhos. */
export function LoaderIcon({ loader }: { loader: InstanceView["loader"] }) {
  return (
    <svg className={`loader-icon li-${loader}`} viewBox="0 0 24 24" aria-hidden>
      {loader === "vanilla" && (
        <>
          <path fill="#8a5a37" d="M3 7l9-4 9 4v10l-9 4-9-4z" />
          <path fill="#6f4527" d="M12 11l9-4v10l-9 4z" />
          <path fill="#6fbf4a" d="M3 7l9-4 9 4-9 4z" />
          <path fill="#549a37" d="M3 7l9 4 9-4v3l-3 1.4v-1.6l-3 1.4v2.4l-3 1.4-3-1.4v-1.4l-3-1.4v1.2L3 10z" />
        </>
      )}
      {loader === "forge" && (
        <path fill="#f0a24a" d="M8 5h13v3.5c-3 .2-4.6 1.4-5.2 3.5H15v3l3 2.5V20H7v-2.500l3-2.5v-3H9C7.5 9.8 5.5 8.8 2 8.5V7h6z" />
      )}
      {loader === "fabric" && (
        <>
          <path fill="#dcc99a" d="M4 6l11-3 5 5v10l-11 3-5-5z" />
          <path stroke="#8f7a4d" strokeWidth="1.4" fill="none" d="M4.5 10l11-3 4 4M4.500 13.5l11-3 4 4M9 4.800v14.500M13 3.800v14.500" />
        </>
      )}
      {loader === "neoforge" && (
        <>
          <path fill="#ee7b3d" d="M3 3l5.5 4h7L21 3l-1 9-8 9-8-9z" />
          <path fill="#fbe3cf" d="M4 12l5 1.500L12 21zM20 12l-5 1.500L12 21z" />
          <path fill="#5a2410" d="M7.500 11h3v2h-3zM13.500 11h3v2h-3z" />
        </>
      )}
      {loader === "quilt" && (
        <>
          <rect x="3" y="3" width="8.500" height="8.500" rx="1.5" fill="#c77dff" />
          <rect x="12.500" y="3" width="8.500" height="8.500" rx="1.5" fill="#4cc9f0" />
          <rect x="3" y="12.500" width="8.500" height="8.500" rx="1.5" fill="#f72585" />
          <rect x="12.500" y="12.500" width="8.500" height="8.500" rx="1.5" fill="#ffd166" />
        </>
      )}
    </svg>
  );
}
