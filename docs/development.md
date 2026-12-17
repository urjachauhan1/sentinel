# Development Environment

This document describes the supported development environment for Sentinel and how to verify it.

> **Status:** Phase 1 in progress. The backend connects to a local PostgreSQL database run with Docker Compose (see [Local Database](#local-database)). Backend build, test, and run commands are in [backend/README.md](../backend/README.md). Instructions for other components will be added as each phase begins.

## Supported Environment

| Item | Supported |
| --- | --- |
| Host OS | Windows 10/11 with WSL2 |
| Linux distribution | Ubuntu 24.04 LTS (inside WSL2) |
| Editor | Visual Studio Code with the WSL extension (optional but recommended) |
| Containers | Docker Desktop with WSL2 integration enabled for the Ubuntu distribution |

All tools are installed **natively inside Ubuntu**. Do not rely on Windows installations of Java, Node.js, or Python from within WSL.

Clone and work on the repository inside the Linux filesystem (for example `~/projects/sentinel`), not under `/mnt/c/...`. File operations on the Windows filesystem are much slower from WSL2 and can cause file-watching and permission problems.

## Tool Versions

"Required" lists **preliminary** minimum versions, except where a component's build now confirms them (Java 21 for the backend). The remaining minimums will be revised as each component's build and test suite establishes actual compatibility. "Verified" is the exact version installed in the development environment, recorded so that environment can be reproduced. Newer patch releases are expected to work.

| Tool | Required | Verified | Source |
| --- | --- | --- | --- |
| Ubuntu (WSL2) | 24.04 LTS | 24.04.3 LTS | Microsoft Store / `wsl --install` |
| OpenJDK | 21 | 21.0.13.1 | Ubuntu `openjdk-21-jdk` |
| Maven (system) | optional | 3.8.7 | Ubuntu `maven`. Not used by the backend build, which runs Maven 3.10.3 through the wrapper. |
| CMake | 3.20+ | 3.28.3 | Ubuntu `cmake` |
| GCC (g++) | C++17 support (GCC 9+) | 13.3.0 | Ubuntu `build-essential` |
| GNU Make | any recent | 4.3 | Ubuntu `build-essential` |
| Python | 3.12 | 3.12.3 | Ubuntu `python3.12` |
| pip | any recent | 24.0 | Ubuntu `python3-pip` |
| Python venv | 3.12 | 3.12.3 | Ubuntu `python3.12-venv` |
| nvm | 0.40+ | 0.42.0 | [nvm-sh/nvm](https://github.com/nvm-sh/nvm) |
| Node.js | current LTS | 26.15.0 (LTS) | nvm |
| npm | bundled with Node.js | 11.21.3 | nvm |
| Docker Engine | 24+ | 29.10.2 (Docker Desktop 4.103.0) | Docker Desktop |
| Docker Compose | v2+ | 5.8.1 | Docker Desktop |
| Git | 2.30+ | 2.43.0 | Ubuntu `git` |
| OpenSSL | any recent | 3.0.13 | Ubuntu `openssl` (preinstalled). Used to generate the local database password. |

The backend uses the **Maven Wrapper** (`backend/mvnw`), which downloads a pinned, checksum-verified Maven version (3.10.3) on first use, regardless of the globally installed one. GoogleTest will be fetched by CMake `FetchContent` at a pinned version in Phase 2 and does not need to be installed system-wide.

## Setup

### 1. WSL2 and Ubuntu

From an elevated Windows PowerShell:

```powershell
wsl --install -d Ubuntu-24.04
```

Then, inside Ubuntu, update the package index and install Git and curl (used to clone the repository and download the nvm installer):

```bash
sudo apt update
sudo apt install -y git curl
```

Enabling systemd in `/etc/wsl.conf` is recommended:

```ini
[boot]
systemd=true
```

Run `wsl --shutdown` from Windows after changing `/etc/wsl.conf`.

### 2. Java 21 and Maven

```bash
sudo apt install -y openjdk-21-jdk maven
```

Set `JAVA_HOME` in `~/.bashrc` (declare it only once):

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
```

Verify in a new shell:

```bash
echo "$JAVA_HOME"
java -version
mvn -version   # "Java version" must report 21
```

If several JDKs are installed, select 21 with `sudo update-alternatives --config java` and `sudo update-alternatives --config javac`.

### 3. C++ Toolchain and CMake

```bash
sudo apt install -y build-essential cmake
g++ --version
cmake --version
```

Quick C++17 check, using a fresh temporary directory so no existing files are overwritten or deleted:

```bash
tmpdir="$(mktemp -d)"
echo 'int main(){ if constexpr (__cplusplus >= 201703L) return 0; else return 1; }' > "$tmpdir/cxx17.cpp"
g++ -std=c++17 -Wall -Wextra -o "$tmpdir/cxx17" "$tmpdir/cxx17.cpp" && "$tmpdir/cxx17" && echo "C++17 OK"
rm -rf "$tmpdir"
```

### 4. Python 3.12 and Virtual Environments

```bash
sudo apt install -y python3.12-venv python3-pip
```

Ubuntu marks the system Python as externally managed (PEP 668), so install project packages only inside a virtual environment, never with `sudo pip`. The ML service (Phase 5) will use a virtual environment such as:

```bash
python3.12 -m venv .venv
source .venv/bin/activate
python -m pip --version
deactivate
```

`.venv/` is ignored by Git.

### 5. Native Linux Node.js (nvm)

Install nvm from a pinned official release. Download the installer into a fresh temporary directory and review it before running it:

```bash
tmpdir="$(mktemp -d)"
curl -fsSLo "$tmpdir/nvm-install.sh" https://raw.githubusercontent.com/nvm-sh/nvm/v0.42.0/install.sh
less "$tmpdir/nvm-install.sh"
```

Then run **one** of the following, and remove the temporary directory afterwards:

```bash
# Default: clones the nvm Git repository when git is available
bash "$tmpdir/nvm-install.sh"

# Alternative: downloads only nvm.sh, nvm-exec, and bash_completion with curl or wget
METHOD=script bash "$tmpdir/nvm-install.sh"
```

```bash
rm -rf "$tmpdir"
```

`METHOD=script` is handled by the official installer script (see the `METHOD` handling in `install.sh`). It avoids keeping a Git checkout in `~/.nvm`. Either method produces a working nvm.

The installer appends `NVM_DIR` and loader lines to `~/.bashrc`. Open a new shell before continuing.

The project requires a current Node.js **LTS** release. Either option below satisfies that requirement:

```bash
# General requirement: install the latest LTS release
nvm install --lts
nvm alias default 'lts/*'
```

```bash
# Reproduce the verified environment exactly (see the Tool Versions table)
nvm install 26.15.0
nvm alias default 26.15.0
```

The pinned version reproduces the environment in which the documentation was verified. The latest LTS release may be newer.

Verify that Node.js resolves to the native Linux installation and not to a Windows one:

```bash
command -v node npm npx    # each should be under ~/.nvm/versions/node/
node -p "process.platform" # should print: linux
node --version
npm --version
```

### 6. Docker Desktop Integration

1. Install Docker Desktop on Windows.
2. In Docker Desktop, go to **Settings → General** and enable **Use the WSL 2 based engine**.
3. In **Settings → Resources → WSL Integration**, enable integration for the Ubuntu distribution.
4. Restart the Ubuntu shell (or run `wsl --shutdown` from Windows).

Verify from Ubuntu:

```bash
command -v docker
docker version          # should show both Client and Server sections
docker info
docker compose version
docker run --rm hello-world
```

Do not install a separate Docker Engine inside Ubuntu while Docker Desktop integration is enabled.

#### Troubleshooting: permission denied on `/var/run/docker.sock`

An error such as `permission denied while trying to connect to the Docker daemon socket at unix:///var/run/docker.sock` means the current shell process is not allowed to use the Docker socket. This usually happens because your user is not in the `docker` group, or was added to it but the current session started before that change.

1. Compare the group membership of the **current shell** with the registered membership:

   ```bash
   id                     # groups of the current process
   groups                 # same, as a plain list
   getent group docker    # users registered in the docker group
   ls -l /var/run/docker.sock
   ```

   If `getent group docker` lists your username but `id` and `groups` do not show `docker`, the membership exists but the current session has not picked it up.

2. If your user is already registered in the group, start a shell with refreshed group membership:

   ```bash
   newgrp docker
   docker version
   ```

   `newgrp` affects only the new shell it starts. Other open terminals keep their old groups.

3. To make future sessions inherit the membership, restart the WSL distribution. From Windows PowerShell, run `wsl --terminate Ubuntu-24.04` (or `wsl --shutdown` to stop all distributions), then open a new Ubuntu terminal and repeat step 1.

4. If your user is **not** registered in the group, it can be added with `sudo usermod -aG docker "$USER"`, followed by step 3. Only do this if you accept the privilege implication below.

> **Security note:** Membership in the `docker` group grants effectively root-level privileges, because any member can start containers that mount the host filesystem or run privileged. Grant it only to trusted users.

Do **not** work around this error by running `chmod 666` on the socket, changing the socket's ownership, or installing a second Docker Engine inside Ubuntu. These either expose the daemon to every local user or conflict with Docker Desktop.

### 7. Visual Studio Code

Open the repository from Ubuntu with `code .`. VS Code will prompt you to install the extensions recommended in [`.vscode/extensions.json`](../.vscode/extensions.json). Extensions must be installed **in WSL** (not only locally on Windows) for language tooling to work.

Personal settings (`.vscode/settings.json`, `launch.json`, and so on) are ignored by Git. Only the extension recommendations are shared.

## Environment Verification

Run these commands from a new interactive shell to confirm the toolchain:

```bash
lsb_release -ds
java -version && echo "JAVA_HOME=$JAVA_HOME"
mvn -version
g++ --version | head -1
cmake --version | head -1
python3.12 --version
python3 -m pip --version
venvdir="$(mktemp -d)" && python3.12 -m venv "$venvdir/venv" && "$venvdir/venv/bin/pip" --version; rm -rf "$venvdir"
command -v node npm npx && node --version && npm --version
docker version --format 'Client {{.Client.Version}} / Server {{.Server.Version}}'
docker compose version
git --version
```

## Local Database

The development database is PostgreSQL 18.7 (official image `postgres:18.7-trixie`), defined in [`compose.yaml`](../compose.yaml) at the repository root. It is for local development only.

**Image tag versus digest.** `postgres:18.7-trixie` pins the PostgreSQL version and the Debian release, but a tag is mutable: the image maintainers rebuild it, for example for Debian security updates, so a later pull can produce a different image with the same PostgreSQL version. Only a digest reference (`postgres:18.7-trixie@sha256:...`) identifies byte-identical content. The tag is used so that base-image security fixes are picked up. The digest observed when this setup was verified (2026-12-16) was `sha256:768da55bc59463b98ff61568830df30af8bd092a37cd58b96de65ce3ceb8b2a1`. Check yours with `docker image inspect postgres:18.7-trixie --format '{{index .RepoDigests 0}}'`.

### Compose Architecture

| Item | Value |
| --- | --- |
| Compose project | `sentinel` |
| Service | `postgres` (container `sentinel-postgres-1`, named by Compose) |
| Database / user | `sentinel` / `sentinel_app` |
| Published port | `127.0.0.1:5433` → container `5432`. Loopback only, never all interfaces. `5433` avoids clashing with another PostgreSQL on `5432`. See [Loopback Is Not a Security Boundary](#loopback-is-not-a-security-boundary). |
| Network | `sentinel_backend`, a bridge network used only by this project |
| Volume | `sentinel_postgres-data`, mounted at `/var/lib/postgresql` |
| Health check | `pg_isready` every 10 s (timeout 5 s, 5 retries, 30 s start period, checked every 2 s while starting) |
| Restart policy | `unless-stopped`: restarts with Docker unless you stopped it |

No privileged mode, host networking, shared external networks, or Docker socket mounts are used. Compose prefixes every resource name with the project name (`sentinel`), which keeps them apart from other Compose projects on the same Docker engine. A collision is still possible with another project also named `sentinel` or with a manually created resource of the same name, so check `docker ps -a`, `docker network ls`, and `docker volume ls` if `up` reports a conflict.

**Storage layout.** From PostgreSQL 18, the official image declares its volume at `/var/lib/postgresql` and stores data in the version-specific directory `/var/lib/postgresql/18/docker` (`PGDATA`). Images for 17 and earlier used `/var/lib/postgresql/data`. Mounting the volume at the parent directory lets a future major-version upgrade place a new data directory alongside the old one in the same volume.

**Verified persistence.** Data persistence was verified across a database restart (`docker compose restart postgres`, and `stop`/`start`) of the same container: the server start time changed while the cluster's system identifier and Flyway's history table were preserved. Persistence across container **recreation** (`docker compose down` followed by `up -d`, or an image update) follows from the data living in the named volume rather than the container, but has not been separately verified.

### Create the Local Credentials

Docker Compose reads `.env` from the repository root. Create it **once**, from the repository root (the directory that contains `compose.yaml`). Prerequisite: OpenSSL (`openssl version`; on Ubuntu, `sudo apt install openssl` if it is missing).

```bash
(
  set -eu
  [ -f compose.yaml ] && [ -f .env.example ] || { echo "Run this from the repository root." >&2; exit 1; }
  [ ! -e .env ] || { echo ".env already exists. It was not changed." >&2; exit 1; }
  command -v openssl >/dev/null || { echo "OpenSSL is required: sudo apt install openssl" >&2; exit 1; }
  umask 077
  set -o noclobber
  pw="$(openssl rand -hex 32)"
  [ "${#pw}" -eq 64 ] || { echo "Unexpected password length. .env was not created." >&2; exit 1; }
  PW="$pw" awk '/^SENTINEL_DB_PASSWORD=/ { print "SENTINEL_DB_PASSWORD=" ENVIRON["PW"]; next } { print }' .env.example > .env
  chmod 600 .env
  echo "Created .env"
)
```

What it does:

- Runs in a subshell `( ... )`, so `exit` and `set -eu` do not affect your terminal.
- Refuses to run if `.env` already exists. `set -o noclobber` additionally makes the final redirection fail rather than overwrite a file created in the meantime.
- `umask 077` creates the file readable and writable only by you. `chmod 600` makes that explicit.
- `openssl rand -hex 32` produces 32 random bytes as 64 hexadecimal characters (256 bits). Hexadecimal needs no quoting in either `.env` reader.
- The password is passed to `awk` through an environment variable, not as a command-line argument, and is never printed.

Verify without revealing the value:

```bash
stat -c '%a %n' .env                                    # 600 .env
grep -cE '^SENTINEL_DB_PASSWORD=[0-9a-f]{64}$' .env     # 1 (64 hex characters, as generated above)
git check-ignore -q .env && echo ".env is ignored by Git"
```

Keep `.env` to plain `KEY=value` lines (no `export`, quotes, or `$(...)`), because the backend parses it as a properties file. See [backend/README.md](../backend/README.md#run-locally).

To replace an existing `.env`, move it aside yourself first. The procedure never does this for you. Note that the password is stored in the database only when the volume is first initialized. Changing `SENTINEL_DB_PASSWORD` later does not change it. Either change it inside PostgreSQL (`ALTER ROLE`) or deliberately reset the volume (below).

### Start, Stop, and Inspect

Run from the repository root:

```bash
docker compose up -d postgres      # create (first time) and start
docker compose ps                  # STATUS should show (healthy)
docker compose logs -f postgres    # follow server logs
docker compose exec postgres psql -U sentinel_app -d sentinel   # interactive SQL shell
docker compose stop postgres       # stop; data is kept
docker compose start postgres      # start again
```

### Stopping versus Deleting Data

| Command | Container | Network | Volume (data) |
| --- | --- | --- | --- |
| `docker compose stop` | Stopped, kept | Kept | **Kept** |
| `docker compose down` | Removed | Removed | **Kept**. `up -d` creates a new container that uses the same volume. |
| `docker compose down -v` | Removed | Removed | **Deleted. All stored data is lost permanently.** |

Use `down -v` (or `docker volume rm sentinel_postgres-data`) only to deliberately reset the database. Avoid `docker volume prune` and `docker system prune --volumes`: they can delete volumes that belong to other projects too.

### Database Privileges

The official image's initialization creates the `POSTGRES_USER` role (here `sentinel_app`) as a **superuser**. It also owns every database in this PostgreSQL instance. In this milestone, the backend connects as that role. As a superuser it can bypass all permission checks, create roles and databases, read server files, and run operating-system commands through `COPY ... PROGRAM`. Verified role attributes: superuser, create role, create database, replication, and bypass row-level security are all `true`.

Authentication rules (`pg_hba.conf`) written by the image:

| Connection | Method |
| --- | --- |
| From inside the container (Unix socket, container loopback) | `trust`, no password. Used by `docker compose exec ... psql`. |
| Any other address, including the host through the published port | `scram-sha-256` password |

Only processes that can already run commands in the container (that is, users with Docker access) get passwordless access. Connections from the host, such as the backend's, must present the password.

This is acceptable only for a loopback-only development database. **It is not least-privilege and not production-ready.** It will be replaced by separate administrator, migration, and application roles in [Milestone 1.2.1 — Database privilege separation](roadmap.md#milestone-121--database-privilege-separation), planned before the first domain-specific Flyway migration.

### Loopback Is Not a Security Boundary

Binding the database (`127.0.0.1:5433`) and the backend (`127.0.0.1:8080`) to loopback keeps them unreachable from **other machines**. That is a local-development restriction, not a complete security boundary:

- Any process or user on the same machine can connect to loopback ports.
- With WSL2, Windows programs can usually reach WSL services through `localhost` forwarding, and Docker Desktop typically makes published container ports available on the Windows host's `localhost` as well.
- Web pages open in a local browser can send requests to `localhost` services. Unauthenticated local HTTP endpoints are exposed to attacks such as cross-site request forgery and DNS rebinding.

The database still requires a password for every connection from outside its container, but the backend's HTTP API has no authentication yet. Authentication, authorization, and TLS remain prerequisites for any use beyond a single trusted development machine.

### Troubleshooting

| Symptom | Likely cause | Resolution |
| --- | --- | --- |
| `required variable SENTINEL_DB_PASSWORD is missing a value` from Compose | `.env` missing, or the password line is empty | Create `.env` as described above, from the repository root |
| Backend: `Database password is not configured` | The backend was started without `SPRING_CONFIG_IMPORT`, from a directory where `../.env` is not the root `.env`, or the value is empty | Run from `backend/` with `SPRING_CONFIG_IMPORT='file:../.env[.properties]'` |
| Backend: `Connection to 127.0.0.1:5433 refused` | Database not running, still starting, or on another port | `docker compose ps`. Wait for `(healthy)`. Check `SENTINEL_DB_PORT`. |
| Backend: `password authentication failed for user "sentinel_app"` | The password in `.env` differs from the one stored when the volume was first created | Restore the original password, change it with `ALTER ROLE`, or deliberately reset the volume |
| `Bind for 127.0.0.1:5433 failed: port is already allocated` | Another process or container uses port 5433 | Find it with `ss -ltnp 'sport = :5433'` and `docker ps`, or set a different `SENTINEL_DB_PORT` in `.env` |
| Container stays `(health: starting)` or becomes `unhealthy` | Server failed to start | `docker compose logs postgres` |
| Tests fail with `Could not find a valid Docker environment` | Docker not running or not reachable from WSL | See the Docker section above. The tests need Docker but not the Compose database. |
| Health endpoint returns `503` | Database unreachable | Start the database. The backend recovers automatically. |

## Common Windows/WSL Interoperability Issues

| Symptom | Cause | Resolution |
| --- | --- | --- |
| `node`, `npm`, or `npx` resolves to `/mnt/c/...` | WSL appends the Windows `PATH`. A Windows Node.js installation is found first if nvm is not loaded. | Ensure the nvm lines are in `~/.bashrc` and open a new shell. `command -v node` should point under `~/.nvm`. Keep Windows `PATH` interop enabled. nvm's directory is placed ahead of it. |
| `docker: command not found` or "cannot connect to the Docker daemon" | Docker Desktop is not running, or WSL integration is disabled for this distribution | Start Docker Desktop, enable WSL integration for Ubuntu, then restart the shell |
| `permission denied` on `/var/run/docker.sock` | Current session is not in the `docker` group | See [Troubleshooting: permission denied on `/var/run/docker.sock`](#troubleshooting-permission-denied-on-varrundockersock) |
| Files show every line as modified | CRLF line endings introduced by a Windows editor or Git configuration | The repository's `.gitattributes` enforces LF. Avoid editing via `\\wsl$` with tools that rewrite line endings. Do not set `core.autocrlf=true` inside WSL. |
| `bash: ./script.sh: /bin/bash^M: bad interpreter` | Script saved with CRLF endings | Convert to LF (`.gitattributes` prevents this for committed files) |
| `*:Zone.Identifier` files appear | Files copied from Windows Explorer into WSL carry an alternate data stream | Delete them. They are ignored by `.gitignore`. |
| Very slow builds or `npm install` | Repository is located under `/mnt/c` | Move the repository into the Linux filesystem (`~/...`) |
| `mvn` reports the wrong Java version | `JAVA_HOME` unset or pointing to another JDK | Set `JAVA_HOME` to the Java 21 path and open a new shell |
| `pip install` fails with "externally-managed-environment" | PEP 668 protection on Ubuntu's system Python | Use a virtual environment |
| Ports open in WSL are unreachable from Windows | WSL networking mode or firewall | Use `localhost` from Windows (WSL2 forwards localhost by default). Check the Windows firewall if needed. |

## Prerequisites by Phase

| Phase | Tools required |
| --- | --- |
| 0 — Foundation | Git, VS Code (optional) |
| 1 — Backend and database | Java 21, Maven Wrapper (included in `backend/`), Docker + Compose (PostgreSQL container for development, Testcontainers for tests), OpenSSL (local database password) |
| 2 — Monitoring agent | g++ with C++17, CMake, Make. GoogleTest via CMake `FetchContent`. |
| 3 — Dashboard | Node.js LTS and npm (via nvm) |
| 4 — MVP integration | All of the above. GitHub Actions runs in CI. |
| 5 — Machine learning | Python 3.12, `venv`, pip |
| 6 — Distributed processing | Docker + Compose (Redis container) |
| 7 — Observability and performance | Docker + Compose (Prometheus, Grafana). k6 (installation documented when introduced). |

PostgreSQL, Redis, Prometheus, and Grafana run in Docker containers and do not need to be installed on the host.
