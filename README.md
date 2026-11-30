<div align="center">

# 🥤 Whey Store

### An e-commerce platform for sports nutrition

Discover products, place orders, and track purchases through the online store. Administrators and staff manage products, inventory, orders, and reports through dedicated portals.

<p>
  <img alt="Angular" src="https://img.shields.io/badge/Angular-22-DD0031?logo=angular&logoColor=white">
  <img alt="Spring Boot" src="https://img.shields.io/badge/Spring%20Boot-3.2-6DB33F?logo=springboot&logoColor=white">
  <img alt="Java" src="https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white">
  <img alt="PostgreSQL" src="https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white">
  <img alt="Docker Compose" src="https://img.shields.io/badge/Docker%20Compose-ready-2496ED?logo=docker&logoColor=white">
</p>

</div>

---

## ✨ Overview

Whey Store is an online shop for whey and sports nutrition products. It provides three separate Angular applications for customers, administrators, and staff. The backend uses Spring Boot services organized by business domain and exposes them through an API Gateway.

## 🚀 Features

### 🛍️ Customer store

- Browse, search, filter, and sort products.
- View product details.
- Add products to a cart, with guest cart support and cart merging after sign-in.
- Register and sign in with authentication and role management through Keycloak.
- Place orders and view order history and order details.

### 🧰 Admin and staff portals

- Manage products, orders, inventory, and user accounts.
- Review customers, stock levels, and business activity through dashboards.
- Generate revenue, inventory, invoice, and top-selling product reports.
- Process order workflows and send event-based email notifications.

> Payment is currently implemented as a development mock. Configure and integrate a real payment provider before using the application in production.

## 🧱 Architecture

```text
┌--------┐
│ Angular Store · Admin · Staff                     │
└-----------┬--------------┘
                       │ REST API
                 ┌--─▼--─┐
                 │ API Gateway│ -─ Keycloak
                 └--─┬--─┘
                       │
    ┌-----┬----┼----─┬-----─┐
    ▼          ▼        ▼         ▼           ▼
 Products   Inventory  Cart     Orders     Payments
                                  │            │
                             Workflow · Notifications · Reports
    └-----┬----┴----─┴-----─┘
               ▼
       PostgreSQL · Redis · Kafka · Elasticsearch
```

**Backend services:** API Gateway, Product, Inventory, Cart, Order, Payment, Workflow, Notification, and Report. PostgreSQL stores business data; Redis supports cart storage and request rate limiting; Kafka carries events between services. Keycloak handles authentication and authorization.

## 🛠️ Technology stack

| Area               | Technology                                     |
| ------------------ | ---------------------------------------------- |
| Frontend           | Angular 22, TypeScript, SCSS, Three.js         |
| Backend            | Java 17, Spring Boot 3.2, Spring Cloud Gateway |
| Business workflows | Camunda 7, Apache Kafka                        |
| Storage and cache  | PostgreSQL 16, Redis 7                         |
| Authentication     | Keycloak                                       |
| Reporting          | JasperReports                                  |
| Runtime and build  | Docker Compose, Maven, npm                     |

## ⚙️ Getting started

Configuration is kept in the service that owns it:

- Backend: each service uses `src/main/resources/application.yml`, plus `application-dev.yml` for local runs or `application-docker.yml` for Docker. The obsolete `Backend/config` files and relative imports have been removed.
- Docker: copy `Backend/.env.example` to `Backend/.env` and supply local credentials. Compose reads this file; Java processes launched directly from an IDE require environment variables in the run configuration.
- Frontend: copy `Frontend/.env.example` to `Frontend/.env`. Use `API_URL` for development and `API_URL_PROD` for production. Only these public URLs are emitted into the browser bundle; shell/CI variables override the file.
- `npm start`, `npm run start:admin`, `npm run start:staff` and the corresponding build scripts generate frontend environment files automatically. Production builds of all three portals use `environment.prod.ts`; `/api` must be routed to the gateway by the production reverse proxy.
- Keep `Dockerfile.dev` and `docker-compose.dev.example.yml` for container debugging. They are separate from the normal service Dockerfiles.

Run `npm run test:config` in `Frontend` to check environment generation.

### Requirements

- Node.js and npm compatible with Angular CLI 22.
- Java 17 and Maven (when running the backend outside Docker).
- Docker Engine and the Docker Compose plugin.

### 1. Configure the frontend

From the project root:

```bash
cd Frontend
cp .env.example .env
npm install
```

By default, the frontend connects to the API at `http://localhost:8080/api` and Keycloak at `http://localhost:8090`. Update `Frontend/.env` if your environment uses different addresses.

### 2. Start the backend

From the project root:

```bash
cd Backend
docker compose up --build
```

Compose starts the backend services along with PostgreSQL, Redis, Kafka, Elasticsearch, Keycloak, and MailHog. Elasticsearch indexes product search fields and rebuilds the index from PostgreSQL when Product Service starts. The first startup may take longer while Docker downloads images and builds the services.

### 3. Run the frontend applications

Open a new terminal:

```bash
cd Frontend
npm start
```

Run the portals individually:

```bash
npm run start:admin   # http://localhost:4201
npm run start:staff   # http://localhost:4202
```

The customer store runs at `http://localhost:4200`. To run all three applications at once:

```bash
npm run start:all
```

### Default service URLs

| Service        | URL                     |
| -------------- | ----------------------- |
| Customer store | `http://localhost:4200` |
| Admin portal   | `http://localhost:4201` |
| Staff portal   | `http://localhost:4202` |
| API Gateway    | `http://localhost:8080` |
| Elasticsearch  | `http://localhost:9200` |
| Keycloak       | `http://localhost:8090` |
| MailHog UI     | `http://localhost:8025` |

## 🧑‍💻 Development

### Product search with Elasticsearch

Product Service indexes product names, descriptions, brands, categories, flavors, prices, status, and primary images in the `gymstore_products` index. Product create, update, and delete operations update the index after the PostgreSQL transaction commits. The index is rebuilt from PostgreSQL at service startup; if Elasticsearch is unavailable, product listing falls back to PostgreSQL.

Search through the existing product list API or the dedicated endpoint:

```text
GET /api/products?search=whey&categoryId=1&minPrice=100000&page=0&size=12
GET /api/products/search?q=whey&brandId=2&maxPrice=500000
```

An administrator can rebuild the index after an outage or data repair with `POST /api/products/search/reindex` using an admin access token. The Compose Elasticsearch node has security disabled for local development; use an authenticated, secured Elasticsearch deployment before exposing it outside a development network.

### Build the frontend

```bash
cd Frontend
npm run build       # Customer store
npm run build:admin
npm run build:staff
npm run build:all
```

### Build the backend with Maven

```bash
cd Backend
mvn clean package
```

### Environment configuration

- `Frontend/.env.example`: API Gateway, Keycloak, frontend ports, and sample payment integration variables.
- `Backend/.env.example`: reference variables for backend services running outside the Docker Compose configuration.
- `Backend/docker-compose.yml`: infrastructure and backend services for the Docker environment.

Do not commit secrets or real credentials. Default values in the development configuration are intended for local use only.

### Configure real email delivery

The notification service uses MailHog by default in Docker. To deliver order emails to real inboxes, copy `Backend/.env.example` to `Backend/.env` and set the SMTP values for your provider. For example, a provider using STARTTLS on port 587:

```dotenv
SMTP_HOST=smtp.example.com
SMTP_PORT=587
SMTP_USERNAME=your-smtp-user
SMTP_PASSWORD=your-smtp-password
SMTP_AUTH=true
SMTP_STARTTLS_ENABLE=true
SMTP_STARTTLS_REQUIRED=true
SMTP_SSL_ENABLE=false
MAIL_FROM=verified-sender@example.com
```

Use the SMTP host, port, credentials, and verified sender supplied by your email provider. For implicit TLS on port 465, set `SMTP_SSL_ENABLE=true` and disable STARTTLS. Keep the real password only in `Backend/.env`; never commit it. Restart the notification service after changing these settings. When running the service directly on your host instead of Docker, set `SMTP_HOST=localhost` to use the local MailHog container, or provide the same real SMTP settings in the process environment.

## 📁 Project structure

```text
.
├- Backend/
│   ├- api-gateway/
│   ├- product-service/
│   ├- inventory-service/
│   ├- cart-service/
│   ├- order-service/
│   ├- payment-service/
│   ├- workflow-service/
│   ├- notification-service/
│   ├- report-service/
│   ├- db-migrations/
│   └- docker-compose.yml
├- Frontend/
│   └- src/app/
│       ├- customer/
│       ├- admin/
│       ├- staff/
│       └- shared/
└- keycloak/
    ├- imports/
    └- themes/
```

## 🧭 Troubleshooting

- **The frontend cannot reach the API:** check `API_URL` in `Frontend/.env` and confirm the API Gateway is running at the configured address.
- **Sign-in or authorization fails:** make sure Keycloak is available at `KEYCLOAK_URL` and the `gymstore` realm has been imported.
- **A backend service does not start:** check service health and logs from the `Backend` directory:

  ```bash
  docker compose ps
  docker compose logs -f <service-name>
  ```

- **Environment changes are not reflected:** restart the frontend so its prestart configuration script can regenerate the Angular environment files.

## 🧩 Extending the application

Whey Store is organized by business services rather than a third-party plugin system. When adding a feature, place backend logic in the relevant service, expose endpoints through the API Gateway, and add the corresponding UI to the customer, admin, or staff application. Use Kafka events for workflows that need to notify other services.

## 🔗 Project resources

- [Frontend environment example](Frontend/.env.example)
- [Backend environment example](Backend/.env.example)
- [Docker Compose configuration](Backend/docker-compose.yml)
- [Keycloak realm import](keycloak/imports/gymstore-realm.json)
