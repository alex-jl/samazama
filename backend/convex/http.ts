import { httpRouter } from "convex/server";
import { httpAction } from "./_generated/server";
import { APP_RETURN_PATH, HOSHI_RETURN_PATH } from "./auth";

const http = httpRouter();

function appReturn(appUrl: string) {
  return httpAction(async (_ctx, request) => {
    const { search } = new URL(request.url);
    return new Response(null, {
      status: 302,
      headers: { Location: `${appUrl}${search}` },
    });
  });
}

http.route({ path: APP_RETURN_PATH, method: "GET", handler: appReturn("samazama://oauth") });
http.route({ path: HOSHI_RETURN_PATH, method: "GET", handler: appReturn("hoshi://samazama/oauth") });

export default http;
