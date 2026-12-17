FROM nginx:1.30-alpine

# Same origin: API_BASE "" and CSP 'self'; the build fails if localhost:8080 is left
COPY frontend/ /usr/share/nginx/html/
RUN sed -i "s#export const API_BASE = 'http://localhost:8080';#export const API_BASE = '';#" \
        /usr/share/nginx/html/js/config.js \
 && sed -i "s#connect-src http://localhost:8080#connect-src 'self'#" /usr/share/nginx/html/*.html \
 && ! grep -rn "localhost:8080" /usr/share/nginx/html

COPY nginx/snippets/ /etc/nginx/snippets/
COPY nginx/default.conf /etc/nginx/conf.d/default.conf
