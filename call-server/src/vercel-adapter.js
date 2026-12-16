import worker from "./worker.js";

// Rewrites may change the URL seen by a function; bind each entry point to its
// intended route before handing the request to the shared Worker implementation.
export function route(path) {
  return {
    fetch(request) {
      return worker.fetch(new Request(new URL(path, request.url), request), process.env);
    },
  };
}
