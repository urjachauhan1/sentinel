# Development Environment

This document describes the supported development environment for Sentinel and how to verify it.

> **Status:** Phase 1 in progress. The backend skeleton exists. Its build, test, and run commands are in [backend/README.md](../backend/README.md). Instructions for other components will be added as each phase begins.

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
| 1 — Backend and database | Java 21, Maven Wrapper (included in `backend/`), Docker + Compose (PostgreSQL container, from Milestone 1.2) |
| 2 — Monitoring agent | g++ with C++17, CMake, Make. GoogleTest via CMake `FetchContent`. |
| 3 — Dashboard | Node.js LTS and npm (via nvm) |
| 4 — MVP integration | All of the above. GitHub Actions runs in CI. |
| 5 — Machine learning | Python 3.12, `venv`, pip |
| 6 — Distributed processing | Docker + Compose (Redis container) |
| 7 — Observability and performance | Docker + Compose (Prometheus, Grafana). k6 (installation documented when introduced). |

PostgreSQL, Redis, Prometheus, and Grafana run in Docker containers and do not need to be installed on the host.
