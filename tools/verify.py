"""Verify the actual shaded deliverable. Run in GitHub Actions."""
from pathlib import Path
from zipfile import ZipFile
from link_check import verify

jar, = Path("build/libs").glob("KaleidoscopeCookeryPlugin-*.jar")
with ZipFile(jar) as archive:
    assert "name: KaleidoscopeCookeryPlugin" in archive.read("plugin.yml").decode().splitlines()
    for event in ["SickleHarvestEvent", "KaleidoscopeGameplayEvent", "PotExtractDishEvent",
                  "StockpotExtractDishEvent", "ShawarmaExtractEvent", "SteamerBreakFullEvent",
                  "PotStirFryEvent", "MillstoneGrindCompleteEvent"]:
        archive.getinfo("net/kaleidoscope/cookery/api/event/" + event + ".class")
    for event in ("ChoppingBoardCutEvent", "PotShovelHitEvent"):
        for stage in ("Pre", "Post"):
            archive.getinfo(f"net/kaleidoscope/cookery/api/event/{event}${stage}.class")
    for rev in (*[f"1_21_R{i}" for i in range(1, 8)], "26_1_R1", "26_2_R1", "26_3_R1"):
        archive.getinfo(f"net/kaleidoscope/cookery/nms/v{rev}/NmsV{rev}.class")
    assert not any(n.startswith("net/momirealms/craftengine/") for n in archive.namelist())
print(f"{jar}: plugin identity, events and 26.x adapters verified")

verify(jar)
