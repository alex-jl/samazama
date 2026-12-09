import { setupConvexAuth } from "@convex-dev/auth/server";
import { setupGoogle } from "@convex-dev/auth/methods/google/server";
import { components, internal } from "./_generated/api";
import { env } from "./_generated/server";

export const APP_RETURN_PATH = "/oauth/app-return";
export const HOSHI_RETURN_PATH = "/oauth/hoshi-return";

const auth = setupConvexAuth({ component: components.auth });
export const { signOut, refreshSession, isAuthenticated } = auth;

export const { startSignInWithGoogle, completeSignInWithGoogle } = setupGoogle(auth, {
  component: components.authGoogle,
  allowedRedirectOrigins: [env.CONVEX_SITE_URL],
}).attachUserCallbacks({ createUser: internal.users.createUser });
