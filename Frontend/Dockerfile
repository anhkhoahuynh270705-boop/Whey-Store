FROM node:24-alpine AS build

WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .

ARG API_URL_PROD=/api
ENV API_URL_PROD=${API_URL_PROD}

RUN npm run config:env \
    && npx ng build whey-store --configuration production --base-href / \
    && npx ng build admin --configuration production --base-href /admin/ \
    && npx ng build staff --configuration production --base-href /staff/

FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/whey-store/browser/ /usr/share/nginx/html/
COPY --from=build /app/dist/admin/browser/ /usr/share/nginx/html/admin/
COPY --from=build /app/dist/staff/browser/ /usr/share/nginx/html/staff/
EXPOSE 80
