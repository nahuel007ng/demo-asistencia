import argparse
import plistlib
import re
import shutil
import subprocess
import tempfile
from pathlib import Path


def compilar(origen: str, destino: Path, firmar: bool) -> None:
    if not re.fullmatch(r"https://[a-zA-Z0-9.-]+(?::[0-9]+)?/?", origen):
        raise SystemExit("Indicá un origen HTTPS sin ruta.")
    directorio_ios = Path(__file__).resolve().parent
    destino = destino.resolve()
    with tempfile.TemporaryDirectory(prefix="asistencia-ios-") as temporal:
        directorio_pruebas = Path(temporal)
        for carpeta in ("MunicipalBleLab", "PruebasIntegracion"):
            shutil.copytree(directorio_ios / carpeta, directorio_pruebas / carpeta)
        shutil.copy2(directorio_ios / "Package.swift", directorio_pruebas)

        opciones = (directorio_ios / "xtool.yml").read_text(encoding="utf-8")
        opciones, cambios = re.subn(r"^bundleID: .+$", "bundleID: dev.municipal.blelab.pruebas", opciones, flags=re.MULTILINE)
        if cambios != 1:
            raise SystemExit("No se pudo configurar el identificador de pruebas.")
        (directorio_pruebas / "xtool.yml").write_text(opciones, encoding="utf-8")

        informacion = plistlib.loads((directorio_ios / "XtoolInfo.plist").read_bytes())
        informacion["AsistenciaOrigenPruebas"] = origen.rstrip("/")
        informacion["CFBundleDisplayName"] = "Asistencia · Pruebas"
        informacion["NSCameraUsageDescription"] = "La app lee el código QR del kiosco para marcar."
        informacion["NSBluetoothAlwaysUsageDescription"] = "La app lee la baliza Bluetooth del kiosco para marcar."
        informacion["NSBluetoothPeripheralUsageDescription"] = informacion["NSBluetoothAlwaysUsageDescription"]
        informacion.pop("NSLocationWhenInUseUsageDescription", None)
        (directorio_pruebas / "XtoolInfo.plist").write_bytes(plistlib.dumps(informacion))

        orden = ["xtool", "dev", "build", "--configuration", "debug", "--ipa"]
        if firmar:
            orden.append("--sign")
        subprocess.run(orden, cwd=directorio_pruebas, check=True)
        destino.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(directorio_pruebas / "xtool" / "MunicipalBleLab.ipa", destino)


if __name__ == "__main__":
    argumentos = argparse.ArgumentParser(description="Compilar la variante iOS de integración con xtool.")
    argumentos.add_argument("origen", help="Origen HTTPS de la API.")
    argumentos.add_argument("destino", type=Path, help="Ruta del IPA de pruebas.")
    argumentos.add_argument("--firmar", action="store_true", help="Firmar el paquete con xtool.")
    opciones = argumentos.parse_args()
    compilar(opciones.origen, opciones.destino, opciones.firmar)
