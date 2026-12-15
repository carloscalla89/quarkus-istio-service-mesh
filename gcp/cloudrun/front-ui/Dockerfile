# Cloud Run: estáticos + proxy same-origin al agente (Cloud Run) y a Keycloak.
# El contexto de build es la raíz del repo (para poder copiar el template de
# nginx que vive aquí); lo usa gcp/cloudrun/deploy.sh:
#   docker build -f gcp/cloudrun/front-ui/Dockerfile -t front-ui .
FROM node:22-alpine AS build
WORKDIR /app
COPY front-ui/package.json front-ui/package-lock.json ./
RUN npm ci
COPY front-ui/ .
RUN npm run build

FROM nginx:alpine
# La imagen oficial de nginx sustituye ${PORT}, ${AGENT_URL} y ${KEYCLOAK_URL}
# con las variables de entorno del contenedor al arrancar.
COPY gcp/cloudrun/front-ui/nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html
ENV PORT=8080
EXPOSE 8080
