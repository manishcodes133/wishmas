# Wishmas web image: the built single-page app served by Caddy, which is also the HTTPS edge and the
# reverse proxy for /api, /ws and /actuator/health (see infrastructure/caddy/Caddyfile, mounted at run time).
#   docker build -t wishmas-web:<version> frontend/
# VITE_API_BASE_URL stays empty for the same-origin deployment; set it only when the API is on
# another origin (then also extend CORS_ALLOWED_ORIGINS and the CSP connect-src).
FROM node:26-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
ARG VITE_API_BASE_URL=""
ENV VITE_API_BASE_URL=${VITE_API_BASE_URL}
RUN npm run build

FROM caddy:2-alpine
COPY --from=build /app/dist /srv
EXPOSE 80 443
