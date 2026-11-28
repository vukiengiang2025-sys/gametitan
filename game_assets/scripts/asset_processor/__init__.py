"""Asset Processing V3: structural inspection and staging-copy optimization."""
from .inspect import AssetParseError, inspect_asset, load_asset, read_glb
from .optimize import optimize_glb, optimize_gltf_dir

__all__ = [
    "AssetParseError",
    "inspect_asset",
    "load_asset",
    "optimize_glb",
    "optimize_gltf_dir",
    "read_glb",
]
