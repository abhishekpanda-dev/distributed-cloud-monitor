FROM node:22-alpine AS build
WORKDIR /app

COPY monitoring-dashboard/package.json monitoring-dashboard/package-lock.json ./
RUN npm ci
COPY monitoring-dashboard/ ./
RUN npm run build

FROM nginxinc/nginx-unprivileged:1.27-alpine
COPY monitoring-dashboard/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 8080
