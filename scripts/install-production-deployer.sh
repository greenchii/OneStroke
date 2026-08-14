#!/usr/bin/env bash
set -Eeuo pipefail

if [[ ${EUID} -ne 0 ]]; then
  echo "Run with sudo: sudo bash scripts/install-production-deployer.sh" >&2
  exit 1
fi

if [[ $# -ne 0 ]]; then
  echo "This installer supports only the production admin account." >&2
  exit 1
fi

deploy_user="admin"
script_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
source_script="${script_dir}/deploy_onestroke.py"
deployer="/usr/local/sbin/deploy-onestroke"
sudoers_file="/etc/sudoers.d/onestroke-deploy"
release_root="/home/${deploy_user}/onestroke-releases"

id "${deploy_user}" >/dev/null
command -v python3 >/dev/null
command -v visudo >/dev/null
[[ -f "${source_script}" ]]

install -o root -g root -m 0755 "${source_script}" "${deployer}"
install -d -o "${deploy_user}" -g "${deploy_user}" -m 0750 "${release_root}"

sudoers_temp="$(mktemp)"
trap 'rm -f -- "${sudoers_temp}"' EXIT
printf '%s\n' \
  "Cmnd_Alias ONESTROKE_DEPLOY = ${deployer} *" \
  "${deploy_user} ALL=(root) NOPASSWD: ONESTROKE_DEPLOY" \
  >"${sudoers_temp}"
chmod 0440 "${sudoers_temp}"
visudo -cf "${sudoers_temp}" >/dev/null
install -o root -g root -m 0440 "${sudoers_temp}" "${sudoers_file}"

echo "Installed ${deployer} and restricted sudo rule for ${deploy_user}."
