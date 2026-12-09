"""Services métier — routing-ai-service."""

from .compare import compare_routes
from .detection import detect_deviation, detect_outliers
from .vrp import solve_vrp

__all__ = ["compare_routes", "detect_deviation", "detect_outliers", "solve_vrp"]