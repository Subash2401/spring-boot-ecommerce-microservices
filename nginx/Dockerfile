# Production web server: serves the frontend and forwards the API to the gateway, on one
# origin. Built from the repository root (compose.prod.yaml: context ".", this file);
# the root .dockerignore sends only frontend/ and nginx/ to the build.
FROM nginx:1.30-alpine

# ---- The frontend, switched to "same origin" ---------------------------------------------
# In development the pages call http://localhost:8080 (the gateway). Here nginx serves pages
# and API on the same address, so API_BASE becomes "" and the CSP allows only 'self'.
# The last line stops the build if any localhost:8080 is left (for example a renamed line).
COPY frontend/ /usr/share/nginx/html/
RUN sed -i "s#export const API_BASE = 'http://localhost:8080';#export const API_BASE = '';#" \
        /usr/share/nginx/html/js/config.js \
 && sed -i "s#connect-src http://localhost:8080#connect-src 'self'#" /usr/share/nginx/html/*.html \
 && ! grep -rn "localhost:8080" /usr/share/nginx/html

# ---- nginx configuration -----------------------------------------------------------------
# One plain-HTTP site (port 80); it replaces the image's own default site.
COPY nginx/snippets/ /etc/nginx/snippets/
COPY nginx/default.conf /etc/nginx/conf.d/default.conf
