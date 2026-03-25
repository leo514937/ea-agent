# AGENTS.md - Agent Coding Guidelines

This document provides guidelines for AI agents working in this codebase.

## Project Overview

- **yu-ai-agent**: AI Super Agent project (Java 21 + Spring Boot 3)
- **Frontend**: React 19 + TypeScript + Vite + TailwindCSS 4
- **Python Sidecar**: FastAPI for ontology extraction (port 8128)
- **API Context Path**: `/api`

## Build & Run Commands

### Java Backend (Maven)
```bash
# Build project
./mvnw clean install
./mvnw clean package

# Run application
./mvnw spring-boot:run

# Run single test
./mvnw test -Dtest=ClassName
./mvnw test -Dtest=ClassName#methodName

# Run specific test class
./mvnw test -Dtest=*Test

# Skip tests
./mvnw clean package -DskipTests
```

### Frontend (npm)
```bash
cd frontend

# Install dependencies
npm install

# Development server (port 5173)
npm run dev

# Production build
npm run build

# Lint code
npm run lint
```

### Python Sidecar Service
```bash
cd services/ontology-langgraph

# Install dependencies
pip install -r requirements.txt

# Run server (port 8128)
uvicorn app:app --host 0.0.0.0 --port 8128
```

### Start Order
1. Python sidecar (localhost:8128) - required for ontology extraction
2. Spring Boot backend (localhost:8123/api)
3. Frontend (localhost:5173)

## Java Code Conventions

### Naming
- **Packages**: lowercase, e.g., `com.yupi.yuaiagent.ontology.service`
- **Classes**: PascalCase, e.g., `OntologyController`
- **Methods/Variables**: camelCase, e.g., `extractNodes()`
- **Constants**: UPPER_SNAKE_CASE

### Import Order (IntelliJ default)
1. java.*
2. javax.*
3. org.springframework.*
4. Other third-party imports
5. Project imports (com.yupi.*)

### REST Controllers
- Use `@RestController` with `@RequestMapping`
- One controller per feature module
- Constructor injection (no `@Autowired` on fields)
- Add Javadoc for public APIs

### Logging
- Use Lombok `@Slf4j`
- Log levels: ERROR for exceptions, INFO/WARN as appropriate

### Error Handling
- Use custom exceptions with meaningful messages
- Return proper HTTP status codes
- Global exception handler via `@ControllerAdvice`

## TypeScript/React Conventions

### File Naming
- Components: PascalCase, e.g., `ExtractionPage.tsx`
- Utils/Hooks: camelCase, e.g., `useOntologyExtraction.ts`
- Types: camelCase, e.g., `ontology.ts`

### React Components
- Use functional components with hooks
- Use TypeScript types/interfaces
- Props interface naming: `ComponentNameProps`

### Styling
- TailwindCSS 4 with `@tailwindcss/vite`
- Use `clsx` for conditional classes
- Use `tailwind-merge` for class merging

### API Calls
- Use axios instance from `api/axios.ts`
- Environment variable: `VITE_API_BASE_URL`

## Configuration

### application.yml
- Server port: 8123
- Context path: /api
- Sidecar URL: http://localhost:8128
- OpenAI API key must be configured for embedding

### Environment Variables
- Frontend: `.env` file with `VITE_API_BASE_URL`

## Architecture

### Main Modules
- `ontology/`: Core ontology extraction (controller, service, model, store)
- `config/`: Spring configuration (CORS, OpenAI properties)
- `constant/`: Application constants

### Data Flow
1. Frontend → REST API → Controller → Service → Sidecar Client
2. Python sidecar handles L0-L3 extraction logic
3. Results stored in in-memory stores (Graph, Chunk, Vector)

## Testing

- Test location: `src/test/java` (mirror of main structure)
- Test framework: JUnit 5 (Spring Boot Test)
- Frontend tests: Not currently configured

## Common Issues

- **500 on extraction**: Ensure Python sidecar is running on port 8128
- **CORS errors**: Check CorsConfig.java configuration
- **API Key errors**: Verify OpenAI key in application.yml
