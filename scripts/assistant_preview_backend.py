"""Launch the isolated preview backend with read-only R2 settings from the existing private env."""
import os
from pathlib import Path
import sys

allowed = {
    "R2_ACCOUNT_ID", "R2_ACCESS_KEY_ID", "R2_SECRET_ACCESS_KEY", "R2_ENDPOINT",
    "R2_PUBLIC_BUCKET", "R2_PRIVATE_BUCKET", "R2_PUBLIC_BASE_URL",
}
env = dict(os.environ)
source = Path(sys.argv[1])
if source.is_file():
    for line in source.read_text().splitlines():
        key, sep, value = line.partition("=")
        key = key.strip()
        if sep and key in allowed and key not in env:
            value = value.strip()
            if len(value) >= 2 and value[0] == value[-1] and value[0] in "\"'":
                value = value[1:-1]
            env[key] = value
# The preview may read existing media. Storage mutations remain disabled.
os.execvpe("java", ["java", "-Dnova.images.read-only=true", "-jar", sys.argv[2]], env)
