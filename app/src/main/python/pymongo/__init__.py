"""Minimal stub for pymongo so spotapi.utils.saver imports cleanly on Android."""


class MongoClient:  # pragma: no cover
    def __init__(self, *args, **kwargs):
        raise RuntimeError("MongoDB is not available on Android")


__all__ = ["MongoClient"]
