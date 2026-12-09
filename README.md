# Electronics Platform

A full-stack electronics e-commerce platform built with **Spring Boot** and **React**. The platform provides product browsing, shopping cart, checkout, payment processing, order management, customer accounts, and administrative features.

## Tech Stack

### Backend
- Java
- Spring Boot
- Spring Security
- Spring Data JPA / Hibernate
- MySQL
- Flyway Database Migration
- Maven

### Frontend
- React
- JavaScript
- Vite
- Axios
- CSS

## Project Structure

```text
electronics-platform/
|
|-- backend/
|   `-- backend/
|       |-- src/
|       |   |-- main/
|       |   |   |-- java/
|       |   |   `-- resources/
|       |   |       `-- db/migration/
|       |   `-- test/
|       |-- mvnw
|       |-- mvnw.cmd
|       `-- pom.xml
|
|-- frontend/
|   |-- public/
|   |-- src/
|   |-- package.json
|   `-- vite.config.js
|
|-- .gitignore
`-- README.md
```

## Features

- User registration, login, and authentication
- JWT-based authentication and authorization
- Product and category management
- Product specifications and image management
- Shopping cart and wishlist
- Checkout and order management
- Payment integration with SSLCommerz
- Shipping and shipment tracking
- Product reviews and discussions
- Coupons and customer voucher management
- EMI offer management
- Marketplace and messaging
- Real-time notifications
- Admin dashboard and management tools
- Email verification and password reset
- Google authentication
- Database versioning with Flyway

## Prerequisites

Install the following before running the project:

- Java Development Kit (JDK)
- Node.js and npm
- MySQL Server
- Git

## Backend Setup

### 1. Database Configuration

Create a MySQL database for the application.

Configure the required database credentials and application environment variables before starting the backend.

### 2. Navigate to Backend Directory

```bash
cd backend/backend
```

### 3. Run the Spring Boot Application

**Windows:**

```powershell
.\mvnw.cmd spring-boot:run
```

**Linux / macOS:**

```bash
./mvnw spring-boot:run
```

The backend runs on the configured Spring Boot server port (default: `8080`).

### Run Backend Tests

**Windows:**

```powershell
.\mvnw.cmd test
```

**Linux / macOS:**

```bash
./mvnw test
```

## Frontend Setup

### 1. Navigate to Frontend Directory

Open a new terminal from the project root directory:

```bash
cd frontend
```

### 2. Install Dependencies

```bash
npm install
```

### 3. Start Development Server

```bash
npm run dev
```

### 4. Open the Application

Open the local URL displayed in the terminal, usually:

```text
http://localhost:5173
```

### Create Production Build

```bash
npm run build
```

## Environment Configuration

The backend uses environment variables for sensitive configuration, including:

- Database credentials
- JWT secret
- Email encryption and OTP secrets
- Google OAuth credentials
- SSLCommerz credentials
- SMS provider credentials

Configure the required variables in your local environment before running the application.

**Important:** Never commit real passwords, API keys, access tokens, private keys, or production secrets to Git.

## Database Migrations

The project uses Flyway to manage database schema changes.

Migration scripts are located at:

```text
backend/backend/src/main/resources/db/migration/
```

Flyway applies pending migrations when the application starts, according to the configured database settings.

## Development

Run the backend and frontend separately during development.

| Application | Default Port |
|---|---:|
| Spring Boot Backend | 8080 |
| React / Vite Frontend | 5173 |

The frontend API configuration should point to the running backend server.

## License

This project is currently maintained as a private project. No open-source license has been specified.