"""Adaptateurs de routage (remplaçables) — routing-ai-service."""

from .base import RawRoute, RoutingAdapter
from .fallback import FallbackAdapter
from .valhalla import ValhallaAdapter

__all__ = ["RawRoute", "RoutingAdapter", "ValhallaAdapter", "FallbackAdapter"]