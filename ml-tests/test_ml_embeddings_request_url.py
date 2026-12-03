import sys
import types

import pytest

import ml_embeddings


@pytest.mark.parametrize(
    "raw, expected",
    [
        (
            "https://x.vteximg.com.br/arquivos/ids/397270/1 11.jpg?v=638864495045730000",
            "https://x.vteximg.com.br/arquivos/ids/397270/1%2011.jpg?v=638864495045730000",
        ),
        ("//cdn.x.com/a b.png", "https://cdn.x.com/a%20b.png"),
        ("https://x.com/a%20b.jpg", "https://x.com/a%20b.jpg"),
        ("https://x.com/img.jpg?w=1&h=2", "https://x.com/img.jpg?w=1&h=2"),
        ("https://x.com/remera ñandú.jpg", "https://x.com/remera%20%C3%B1and%C3%BA.jpg"),
        ("  https://x.com/a.jpg\n", "https://x.com/a.jpg"),
    ],
)
def test_request_url_encodes_only_what_http_rejects(raw, expected):
    assert ml_embeddings._request_url(raw) == expected


def test_download_image_requests_the_encoded_url(monkeypatch):
    seen = []

    class Response:
        def read(self):
            raise IOError("stop after the request")

    def fake_urlopen(req, timeout):
        seen.append(req.full_url)
        return Response()

    pil = types.ModuleType("PIL")
    pil.Image = types.ModuleType("PIL.Image")
    monkeypatch.setitem(sys.modules, "PIL", pil)
    monkeypatch.setattr("urllib.request.urlopen", fake_urlopen)

    with pytest.raises(IOError):
        ml_embeddings._download_image("https://x.com/1 11.jpg")

    assert seen == ["https://x.com/1%2011.jpg"]
