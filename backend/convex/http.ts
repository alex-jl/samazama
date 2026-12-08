import { httpRouter } from "convex/server";
import { httpAction } from "./_generated/server";
import { APP_RETURN_PATH } from "./auth";

const http = httpRouter();

http.route({
  path: APP_RETURN_PATH,
  method: "GET",
  handler: httpAction(async (_ctx, request) => {
    const { search } = new URL(request.url);
    return new Response(null, {
      status: 302,
      headers: { Location: `samazama://oauth${search}` },
    });
  }),
});

export default http;
