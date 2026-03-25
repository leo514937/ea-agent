# Project Overview

- **Name**: yu-ai-agent
- **Type**: AI Super Agent
- **Java Version**: Java 21
- **Framework**: Spring Boot 3
- **API Context Path**: `/api`

## Tech Stack

### Backend
- Java 21 + Spring Boot 3
- Maven for build management

### Frontend
- React 19
- TypeScript
- Vite
- TailwindCSS 4

### Services
- Python FastAPI sidecar (port 8128) for ontology extraction

## Build & Run Commands

### Java Backend (Maven)
```bash
./mvnw clean install
./mvnw clean package
./mvnw spring-boot:run
./mvnw test -Dtest=ClassName
./mvnw clean package -DskipTests
```

### Frontend (npm)
```bash
cd frontend
npm install
npm run dev      # port 5173
npm run build
npm run lint
```

### Python Sidecar Service
```bash
cd services/ontology-langgraph
pip install -r requirements.txt
uvicorn app:app --host 0.0.0.0 --port 8128
```

### Start Order
1. Python sidecar (localhost:8128)
2. Spring Boot backend (localhost:8123/api)
3. Frontend (localhost:5173)

## Code Conventions

### Java
- **Packages**: lowercase, e.g., `com.yupi.yuaiagent.ontology.service`
- **Classes**: PascalCase, e.g., `OntologyController`
- **Methods/Variables**: camelCase, e.g., `extractNodes()`
- **Constants**: UPPER_SNAKE_CASE
- **Import Order**: java.* → javax.* → org.springframework.* → third-party → project (com.yupi.*)
- **REST Controllers**: `@RestController`, constructor injection, Javadoc for public APIs
- **Logging**: Lombok `@Slf4j`, ERROR for exceptions
- **Error Handling**: Custom exceptions, proper HTTP status codes, `@ControllerAdvice`

### TypeScript/React
- **Components**: PascalCase, e.g., `ExtractionPage.tsx`
- **Utils/Hooks**: camelCase, e.g., `useOntologyExtraction.ts`
- **Types**: camelCase, e.g., `ontology.ts`
- **Props interface**: `ComponentNameProps`
- **Styling**: TailwindCSS 4, `clsx`, `tailwind-merge`
- **API Calls**: axios from `api/axios.ts`, env var `VITE_API_BASE_URL`

## Configuration

### application.yml
- Server port: 8123
- Context path: /api
- Sidecar URL: http://localhost:8128
- OpenAI API key required for embedding

### Environment Variables
- Frontend: `.env` with `VITE_API_BASE_URL`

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
- Location: `src/test/java` (mirror of main structure)
- Framework: JUnit 5 (Spring Boot Test)

## Common Issues
- **500 on extraction**: Ensure Python sidecar is running on port 8128
- **CORS errors**: Check CorsConfig.java configuration
- **API Key errors**: Verify OpenAI key in application.yml