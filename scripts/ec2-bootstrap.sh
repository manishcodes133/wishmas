#!/usr/bin/env bash
# One-time preparation of a fresh EC2 instance (Ubuntu 22.04/24.04 or Amazon Linux 2023) for
# automatic deployments. Run on the server as the SSH user with sudo rights:
#   curl -fsSL https://raw.githubusercontent.com/<owner>/wishmas/master/scripts/ec2-bootstrap.sh | bash
#   (or copy the file over and run: bash ec2-bootstrap.sh)
# Installs Docker Engine + the Compose plugin, lets the current user run docker, and creates the
# deployment directory. Afterwards create the .env.production file (see docs/PRODUCTION_DEPLOYMENT.md).
set -euo pipefail
DEPLOY_PATH="${DEPLOY_PATH:-/opt/wishmas}"

if ! command -v docker > /dev/null 2>&1; then
    . /etc/os-release
    case "$ID" in
        ubuntu|debian)
            curl -fsSL https://get.docker.com | sudo sh
            ;;
        amzn)
            sudo dnf install -y docker
            sudo mkdir -p /usr/local/lib/docker/cli-plugins
            arch="$(uname -m)"
            sudo curl -fsSL "https://github.com/docker/compose/releases/download/v2.32.4/docker-compose-linux-${arch}" \
                -o /usr/local/lib/docker/cli-plugins/docker-compose
            sudo chmod +x /usr/local/lib/docker/cli-plugins/docker-compose
            ;;
        *)
            echo "Unsupported OS '$ID': install Docker Engine and the Compose plugin manually." >&2
            exit 1
            ;;
    esac
fi

sudo systemctl enable --now docker
sudo usermod -aG docker "$USER"

sudo mkdir -p "$DEPLOY_PATH/infrastructure"
sudo chown -R "$USER:$USER" "$DEPLOY_PATH"

docker --version || sudo docker --version
sudo docker compose version

cat <<EOF

Done. Next steps:
  1. Log out and back in (so '$USER' can run docker without sudo).
  2. Create $DEPLOY_PATH/infrastructure/.env.production from infrastructure/production.env.example,
     fill in every value, then: chmod 600 $DEPLOY_PATH/infrastructure/.env.production
  3. Push to master: GitHub Actions deploys automatically.
EOF
