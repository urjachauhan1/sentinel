# Contributing

Sentinel is a personal engineering project. These guidelines record the conventions used in the repository. Issues and suggestions are welcome.

## Development Environment

See [docs/development.md](docs/development.md) for required tools, versions, and setup instructions.

## Development Conventions

- Work in small, focused changes that address one concern at a time.
- Follow the formatting rules in [`.editorconfig`](.editorconfig). Text files use UTF-8. LF is the default line-ending convention. The only exceptions are Windows-specific scripts (`*.bat`, `*.cmd`, `*.ps1`), which use CRLF. Both rules are defined in [`.gitattributes`](.gitattributes).
- Keep components separated as described in [docs/architecture.md](docs/architecture.md). Only the backend accesses the database.
- Never commit credentials, tokens, or `.env` files. Use environment variables, with placeholder values in [`.env.example`](.env.example).
- Do not introduce new frameworks, languages, or infrastructure without documenting why they are needed.
- Update documentation when behavior, configuration, or setup changes.
- Clearly distinguish implemented functionality from planned functionality.

### Component Conventions

| Component | Conventions |
| --- | --- |
| Backend (Java) | Constructor injection; DTOs at API boundaries; Bean Validation on requests; Flyway for all schema changes |
| Agent (C++17) | RAII and standard library facilities; explicit handling of parse and network failures; bounded retries |
| ML service (Python) | Separate preprocessing, training, and inference; fixed random seeds; no data leakage between training and evaluation |
| Frontend (TypeScript) | Strict type checking; API access separated from presentation; explicit loading, empty, and error states |

## Testing Expectations

- Add or update automated tests for every behavior change, including invalid input and failure cases.
- Run the relevant test suite locally before committing. Per-component commands are documented in each component's README, for example [backend/README.md](backend/README.md).
- Never remove or weaken a test to make a build pass.
- Distinguish unit, integration, end-to-end, and performance tests.
- Report performance figures only when they come from real, reproducible measurements.

## Commit Messages

Use the [Conventional Commits](https://www.conventionalcommits.org/) format:

```text
<type>(<optional scope>): <short imperative summary>

<optional body explaining what changed and why>
```

Common types: `feat`, `fix`, `docs`, `test`, `refactor`, `build`, `ci`, `chore`.
Common scopes: `backend`, `agent`, `frontend`, `ml`, `infra`, `docs`.

Examples:

```text
feat(backend): add host registration endpoint
fix(agent): handle missing fields in /proc/meminfo
docs: document local PostgreSQL setup
```

Keep the summary line under about 72 characters and write it in the imperative mood ("add", not "added").

## Reporting Issues

Open a GitHub issue that includes:

- A clear description of the problem or proposal.
- Steps to reproduce, with expected and actual behavior.
- The affected component and relevant environment details (OS, tool versions).
- Relevant logs or error output, with any secrets or private host details removed.

Do not report security-sensitive problems in public issues. Contact the repository owner privately through GitHub instead.
