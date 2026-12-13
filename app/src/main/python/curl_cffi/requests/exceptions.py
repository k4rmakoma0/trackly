"""Exception aliases matching curl_cffi.requests.exceptions."""

from requests.exceptions import (
    ConnectionError,
    HTTPError,
    RequestException,
    Timeout,
    TooManyRedirects,
)

RequestsError = RequestException

__all__ = [
    "RequestException",
    "RequestsError",
    "HTTPError",
    "ConnectionError",
    "Timeout",
    "TooManyRedirects",
]
