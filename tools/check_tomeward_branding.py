"""Check identity-facing resources without removing upstream attribution or changing storage keys."""
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path("app/src/main/res")
identity_keys = {"app_name", "shell_tagline", "login_tagline", "cd_tomeward_logo", "settings_about_title",
                 "release_download_permission_required", "release_download_signer_mismatch",
                 "release_download_signer_unknown", "release_download_apk_verification_failed",
                 "notif_cover_saved", "settings_download_location_managed_subfolder"}
errors = []
for path in root.glob("values*/strings*.xml"):
    for element in ET.parse(path).getroot().findall("string"):
        name = element.attrib.get("name")
        if name not in identity_keys:
            continue
        value = "".join(element.itertext())
        if "lagrange" in value.casefold() or "bookorbit" in value.casefold() or "Tomeward" in value:
            errors.append(f"{path}: {name}: stale identity")
        if name == "app_name" and value != "TomeWard Mobile":
            errors.append(f"{path}: {name}: expected TomeWard Mobile")
if errors:
    raise SystemExit("\n".join(errors))
print("TomeWard identity resource check passed")
