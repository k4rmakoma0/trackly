"""requests-backed compatibility layer for curl_cffi.requests."""

from __future__ import annotations

from typing import Any
import requests as _requests
from requests import Response
from . import exceptions

BrowserTypeLiteral = str
BrowserType = str

_DEFAULT_UA = (
    "Mozilla/5.0 (Linux; Android 16; Pixel 10 Pro) "
    "AppleWebKit/537.36 (KHTML, like Gecko) "
    "Chrome/132.0.0.0 Mobile Safari/537.36"
)

_IGNORED_KWARGS = {
    "impersonate",
    "ja3",
    "akamai",
    "extra_fp",
    "default_headers",
    "default_encoding",
    "curl_options",
    "http_version",
    "debug",
    "interface",
    "cert",
    "max_clients",
}


class Session(_requests.Session):
    """Drop-in replacement for curl_cffi.requests.Session using std requests."""

    def __init__(self, *args: Any, **kwargs: Any) -> None:
        self.impersonate = kwargs.pop("impersonate", None)
        for key in list(kwargs.keys()):
            if key in _IGNORED_KWARGS:
                kwargs.pop(key, None)
        super().__init__()
        self.headers.setdefault("User-Agent", _DEFAULT_UA)
        self.headers.setdefault("Accept-Language", "en-US,en;q=0.9,es;q=0.8")
        if "headers" in kwargs and isinstance(kwargs["headers"], dict):
            self.headers.update(kwargs["headers"])
        if "proxies" in kwargs and isinstance(kwargs["proxies"], dict):
            self.proxies.update(kwargs["proxies"])

    def request(self, method: str, url: str, *args: Any, **kwargs: Any) -> Response:
        for key in list(kwargs.keys()):
            if key in _IGNORED_KWARGS:
                kwargs.pop(key, None)
        kwargs.setdefault("timeout", 8)
        return super().request(method, url, *args, **kwargs)


def request(method: str, url: str, **kwargs: Any) -> Response:
    with Session() as session:
        return session.request(method, url, **kwargs)


def get(url: str, **kwargs: Any) -> Response:
    return request("GET", url, **kwargs)


def post(url: str, **kwargs: Any) -> Response:
    return request("POST", url, **kwargs)


def put(url: str, **kwargs: Any) -> Response:
    return request("PUT", url, **kwargs)


def delete(url: str, **kwargs: Any) -> Response:
    return request("DELETE", url, **kwargs)


def head(url: str, **kwargs: Any) -> Response:
    return request("HEAD", url, **kwargs)


__all__ = [
    "BrowserType",
    "BrowserTypeLiteral",
    "Session",
    "Response",
    "exceptions",
    "request",
    "get",
    "post",
    "put",
    "delete",
    "head",
]
