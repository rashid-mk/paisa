"""Bundle only project sources and pinned development dependencies' manifests."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

root = Path(__file__).resolve().parents[1]
files = [
    ".github/FUNDING.yml", ".gitignore", "gradle.properties", "settings.gradle", "gradlew", "gradlew.bat",
    "app/build.gradle", "README.md", "CHECKLIST.md", "LICENSE", "PRIVACY.md", "SUPPORT.md", "CHANGELOG.md", "tools/export_icon.py", "pc/app.tsx", "pc/test.cjs",
    "pc/package.json", "pc/package-lock.json", "tools/check_schema.py", "tools/package_source.py"
]
for directory in ("fastlane", "packaging/fdroid", "gradle/wrapper", "app/src", "app/schemas"):
    files.extend(str(p.relative_to(root)) for p in (root/directory).rglob("*") if p.is_file())
output = root/"build/Paisa-source.zip"
output.parent.mkdir(exist_ok=True)
with ZipFile(output, "w", ZIP_DEFLATED) as archive:
    for rel in sorted(files):
        archive.write(root/rel, "Paisa/"+rel)
with ZipFile(output) as archive:
    assert archive.testzip() is None
    assert not any(".signing" in p or "local.properties" in p for p in archive.namelist())
print(output, len(files), "files")
