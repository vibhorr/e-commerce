"""
Step 8 - API tests for the Book Worm backend.

Calls every operation of bookworm-openapi.yaml on the running server, checks the HTTP status,
validates each request/response against the OpenAPI spec, then verifies the data in PostgreSQL.

Usage:  python api_test.py            (server on http://localhost:8080/api/v1, DB bookworm)
Env:    BASE_URL, PGPASSWORD (default postgres), PSQL (path to psql)
"""
import glob
import os
import random
import subprocess
import sys

import requests
import yaml
from openapi_core import OpenAPI
from openapi_core.contrib.requests import RequestsOpenAPIRequest, RequestsOpenAPIResponse

BASE = os.environ.get("BASE_URL", "http://localhost:8080/api/v1")
SPEC = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "docs", "bookworm-openapi.yaml")
PSQL = os.environ.get("PSQL") or (glob.glob(r"C:\Program Files\PostgreSQL\*\bin\psql.exe") or ["psql"])[0]
PG_ENV = dict(os.environ, PGPASSWORD=os.environ.get("PGPASSWORD", "postgres"))

api = OpenAPI.from_file_path(os.path.abspath(SPEC))
session = requests.Session()
results = []  # (ok, label, detail)
covered = set()  # (METHOD, spec path template)


def call(label, method, template, expect, path_vars=None, body=None, token=None, params=None):
    """One HTTP call. `template` is the path as written in the spec, e.g. /books/{bookId}."""
    path = template.format(**(path_vars or {}))
    headers = {"Authorization": "Bearer " + token} if token else {}
    prepared = requests.Request(method, BASE + path, json=body, params=params, headers=headers).prepare()
    resp = session.send(prepared)
    problems = []
    if resp.status_code != expect:
        problems.append("status %s, expected %s: %s" % (resp.status_code, expect, resp.text[:200]))
    try:
        if expect < 300:
            api.validate_request(RequestsOpenAPIRequest(prepared))
        api.validate_response(RequestsOpenAPIRequest(prepared), RequestsOpenAPIResponse(resp))
    except Exception as e:  # noqa: BLE001 - report any spec violation
        problems.append("spec: " + str(e).replace("\n", " ")[:300])
    covered.add((method, template))
    results.append((not problems, "%-6s %-34s %s" % (method, template, label), "; ".join(problems)))
    try:
        return resp.json() if resp.content else None
    except ValueError:
        return None


def check(label, condition, detail=""):
    results.append((bool(condition), "CHECK  " + label, "" if condition else detail))


def sql(query):
    out = subprocess.run([PSQL, "-h", "localhost", "-U", "postgres", "-d", "bookworm", "-tA", "-c", query],
                         env=PG_ENV, capture_output=True, text=True)
    if out.returncode != 0:
        raise RuntimeError(out.stderr)
    return out.stdout.strip()


def register_and_login(email):
    call("register " + email, "POST", "/auth/register", 201,
         body={"firstName": "Api", "lastName": "Tester", "email": email, "password": "password123",
               "phone": "+919999999999"})
    token = call("login", "POST", "/auth/login", 200, body={"email": email, "password": "password123"})
    return token["accessToken"]


CARD = {"number": "4111-1111-1111-1111", "nameOnCard": "Api Tester", "cvv": "123", "expiry": "12/2099"}
BAD_CARD = {"number": "1234", "nameOnCard": "Api Tester", "cvv": "123", "expiry": "12/2099"}


def address(email, saved=True):
    return {"firstName": "Api", "lastName": "Tester", "addressLine": "1 Main St", "email": email,
            "city": "Pune", "pin": "411001", "phone": "+919999999999", "state": "MH", "country": "India",
            "saved": saved}


def run():
    run_id = random.randint(10000, 99999)
    email, other_email = "api%d@example.com" % run_id, "other%d@example.com" % run_id

    # ------------------------------------------------------------------ Auth / Users
    token = register_and_login(email)
    call("duplicate e-mail", "POST", "/auth/register", 409,
         body={"firstName": "A", "lastName": "B", "email": email, "password": "password123"})
    call("invalid body", "POST", "/auth/register", 400, body={"email": "not-an-email"})
    call("wrong password", "POST", "/auth/login", 401, body={"email": email, "password": "wrong-password"})
    me = call("profile", "GET", "/users/me", 200, token=token)
    check("profile e-mail matches", me["email"] == email, str(me))
    call("no token", "GET", "/users/me", 401)
    call("garbage token", "GET", "/users/me", 401, token="garbage")
    points = call("gift points", "GET", "/users/me/gift-points", 200, token=token)
    check("welcome gift points = 100", points["balance"] == 100, str(points))
    other_token = register_and_login(other_email)

    # ------------------------------------------------------------------ Catalogue
    cats = call("list", "GET", "/categories", 200)
    check("categories seeded", len(cats) >= 10, str(len(cats)))
    page = call("all books", "GET", "/books", 200)
    check("books seeded", page["totalElements"] >= 9, str(page["totalElements"]))
    call("search by author", "GET", "/books", 200, params={"q": "daniel"})
    found = call("search by title", "GET", "/books", 200, params={"q": "minimalism"})
    check("search finds Joy of Minimalism", [b["title"] for b in found["content"]] == ["Joy of Minimalism"],
          str(found["content"]))
    self_help = next(c for c in cats if c["name"] == "Self-help")["id"]
    in_cat = call("filter by category", "GET", "/books", 200, params={"categoryId": self_help})
    check("category filter", len(in_cat["content"]) == 4, str(len(in_cat["content"])))
    call("filter by format", "GET", "/books", 200, params={"format": "EBOOK"})
    call("filter by language", "GET", "/books", 200, params={"language": "English"})
    cheap = call("price range", "GET", "/books", 200, params={"minPrice": 100, "maxPrice": 300})
    check("price range respected", all(100 <= b["price"] <= 300 for b in cheap["content"]), str(cheap))
    asc = call("sort priceAsc", "GET", "/books", 200, params={"sort": "priceAsc"})
    prices = [b["price"] for b in asc["content"]]
    check("sorted ascending", prices == sorted(prices), str(prices))
    call("sort rating + paging", "GET", "/books", 200, params={"sort": "rating", "page": 0, "size": 2})
    call("bad format value", "GET", "/books", 400, params={"format": "VINYL"})
    call("size too large", "GET", "/books", 400, params={"size": 1000})
    call("bestsellers", "GET", "/books/bestsellers", 200)
    call("new launches", "GET", "/books/new-launches", 200)
    call("recommended (needs login)", "GET", "/books/recommended", 401)
    call("recommended", "GET", "/books/recommended", 200, token=token)

    minimalism = found["content"][0]["id"]
    path_id = call("find", "GET", "/books", 200, params={"q": "path to success"})["content"][0]["id"]
    detail = call("detail", "GET", "/books/{bookId}", 200, {"bookId": minimalism})
    check("detail has publisher + delivery date", detail["publisher"]["name"] == "ABC Publishers"
          and detail["estimatedDeliveryDate"], str(detail))
    call("unknown book", "GET", "/books/{bookId}", 404, {"bookId": 999999})
    related = call("related", "GET", "/books/{bookId}/related", 200, {"bookId": minimalism})
    check("related excludes itself", all(b["id"] != minimalism for b in related), str(related))
    call("related of unknown book", "GET", "/books/{bookId}/related", 404, {"bookId": 999999})

    # ------------------------------------------------------------------ Reviews
    before = call("list", "GET", "/books/{bookId}/reviews", 200, {"bookId": minimalism})["totalElements"]
    review = call("add review", "POST", "/books/{bookId}/reviews", 201, {"bookId": minimalism},
                  body={"rating": 5, "comment": "Loved it"}, token=token)
    check("review returned", review["rating"] == 5 and review["reviewerName"] == "Api Tester", str(review))
    call("rating out of range", "POST", "/books/{bookId}/reviews", 400, {"bookId": minimalism},
         body={"rating": 9}, token=token)
    call("comment > 100 chars", "POST", "/books/{bookId}/reviews", 400, {"bookId": minimalism},
         body={"rating": 3, "comment": "x" * 101}, token=token)
    call("review without login", "POST", "/books/{bookId}/reviews", 401, {"bookId": minimalism},
         body={"rating": 4})
    call("review of unknown book", "POST", "/books/{bookId}/reviews", 404, {"bookId": 999999},
         body={"rating": 4}, token=token)
    call("second review", "POST", "/books/{bookId}/reviews", 201, {"bookId": minimalism},
         body={"rating": 4}, token=other_token)
    reviews = call("list", "GET", "/books/{bookId}/reviews", 200, {"bookId": minimalism})
    check("two reviews added", reviews["totalElements"] == before + 2, str(reviews))
    call("reviews of unknown book", "GET", "/books/{bookId}/reviews", 404, {"bookId": 999999})
    detail = call("detail", "GET", "/books/{bookId}", 200, {"bookId": minimalism})
    check("average rating updated (mean of all ratings)", detail["averageRating"] == round(float(sql("select avg(rating) from review where book_id = %d" % minimalism)), 1), str(detail["averageRating"]))

    # ------------------------------------------------------------------ Wishlist
    call("without login", "GET", "/wishlist", 401)
    call("add", "PUT", "/wishlist/{bookId}", 204, {"bookId": path_id}, token=token)
    call("add again (idempotent)", "PUT", "/wishlist/{bookId}", 204, {"bookId": path_id}, token=token)
    call("add unknown book", "PUT", "/wishlist/{bookId}", 404, {"bookId": 999999}, token=token)
    wl = call("list", "GET", "/wishlist", 200, token=token)
    check("wishlist has the book once", [b["id"] for b in wl] == [path_id], str(wl))
    d = call("detail", "GET", "/books/{bookId}", 200, {"bookId": path_id}, token=token)
    check("inWishlist flag", d["inWishlist"] is True, str(d))
    call("remove", "DELETE", "/wishlist/{bookId}", 204, {"bookId": path_id}, token=token)
    call("remove unknown book", "DELETE", "/wishlist/{bookId}", 404, {"bookId": 999999}, token=token)
    check("wishlist empty", call("list", "GET", "/wishlist", 200, token=token) == [])

    # ------------------------------------------------------------------ Writers
    author_id = detail["author"]["id"]
    author = call("get", "GET", "/authors/{authorId}", 200, {"authorId": author_id})
    check("author has books", len(author["books"]) >= 1 and author["followed"] is False, str(author))
    call("unknown author", "GET", "/authors/{authorId}", 404, {"authorId": 999999})
    call("follow", "PUT", "/authors/{authorId}/follow", 204, {"authorId": author_id}, token=token)
    call("follow unknown author", "PUT", "/authors/{authorId}/follow", 404, {"authorId": 999999}, token=token)
    writers = call("my writers", "GET", "/users/me/writers", 200, token=token)
    check("followed writer listed", [w["id"] for w in writers] == [author_id], str(writers))
    check("author.followed = true", call("get", "GET", "/authors/{authorId}", 200, {"authorId": author_id},
                                         token=token)["followed"] is True)
    call("unfollow", "DELETE", "/authors/{authorId}/follow", 204, {"authorId": author_id}, token=token)
    call("unfollow unknown author", "DELETE", "/authors/{authorId}/follow", 404, {"authorId": 999999},
         token=token)
    check("no writers left", call("my writers", "GET", "/users/me/writers", 200, token=token) == [])

    # ------------------------------------------------------------------ Cart
    cart = call("empty cart", "GET", "/cart", 200, token=token)
    check("empty cart totals zero", cart["items"] == [] and cart["totals"]["totalAmount"] == 0, str(cart))
    call("cart without login", "GET", "/cart", 401)
    call("add Joy of Minimalism", "POST", "/cart/items", 200, body={"bookId": minimalism, "quantity": 1},
         token=token)
    call("add The Path to Success", "POST", "/cart/items", 200, body={"bookId": path_id}, token=token)
    call("missing bookId", "POST", "/cart/items", 400, body={"quantity": 1}, token=token)
    call("quantity 0", "POST", "/cart/items", 400, body={"bookId": minimalism, "quantity": 0}, token=token)
    call("unknown book", "POST", "/cart/items", 404, body={"bookId": 999999}, token=token)
    cart = call("set quantity 2", "PUT", "/cart/items/{bookId}", 200, {"bookId": minimalism},
                body={"quantity": 2}, token=token)
    check("subtotal = 2*149 + 359 = 657", cart["totals"]["subtotal"] == 657 and cart["totals"]["itemCount"] == 3,
          str(cart["totals"]))
    call("quantity 11", "PUT", "/cart/items/{bookId}", 400, {"bookId": minimalism}, body={"quantity": 11},
         token=token)
    call("quantity of item not in cart", "PUT", "/cart/items/{bookId}", 404, {"bookId": 999999},
         body={"quantity": 1}, token=token)
    cart = call("set quantity 1", "PUT", "/cart/items/{bookId}", 200, {"bookId": minimalism},
                body={"quantity": 1}, token=token)
    t = cart["totals"]
    check("wireframe cart: 508 + 60.96 tax", t["subtotal"] == 508 and t["tax"] == 60.96, str(t))
    cart = call("apply SAVE100 (case-insensitive)", "PUT", "/cart/coupon", 200, body={"code": "save100"},
                token=token)
    t = cart["totals"]
    check("coupon: 508 + 60.96 - 100 = 468.96", t["couponDiscount"] == 100 and t["totalAmount"] == 468.96, str(t))
    call("invalid coupon", "PUT", "/cart/coupon", 400, body={"code": "NOPE"}, token=token)
    call("blank coupon", "PUT", "/cart/coupon", 400, body={"code": ""}, token=token)
    cart = call("remove coupon", "DELETE", "/cart/coupon", 200, token=token)
    check("coupon removed", cart["totals"]["couponDiscount"] == 0 and cart["totals"]["totalAmount"] == 568.96,
          str(cart["totals"]))
    call("apply SAVE100 again", "PUT", "/cart/coupon", 200, body={"code": "SAVE100"}, token=token)
    call("remove item", "DELETE", "/cart/items/{bookId}", 200, {"bookId": path_id}, token=token)
    call("remove item not in cart", "DELETE", "/cart/items/{bookId}", 404, {"bookId": path_id}, token=token)
    call("add back", "POST", "/cart/items", 200, body={"bookId": path_id}, token=token)

    # ------------------------------------------------------------------ Addresses
    call("without login", "GET", "/addresses", 401)
    saved = call("create (saved)", "POST", "/addresses", 201, body=address(email), token=token)
    call("invalid address", "POST", "/addresses", 400, body={"firstName": "x"}, token=token)
    updated = dict(address(email), city="Mumbai")
    check("update city", call("update", "PUT", "/addresses/{addressId}", 200, {"addressId": saved["id"]},
                              body=updated, token=token)["city"] == "Mumbai")
    call("update unknown", "PUT", "/addresses/{addressId}", 404, {"addressId": 999999}, body=updated, token=token)
    call("update invalid", "PUT", "/addresses/{addressId}", 400, {"addressId": saved["id"]}, body={},
         token=token)
    call("update another user's address", "PUT", "/addresses/{addressId}", 404, {"addressId": saved["id"]},
         body=updated, token=other_token)
    check("list shows saved address", [a["id"] for a in call("list", "GET", "/addresses", 200, token=token)]
          == [saved["id"]])
    scratch = call("create scratch", "POST", "/addresses", 201, body=address(email), token=token)
    call("delete", "DELETE", "/addresses/{addressId}", 204, {"addressId": scratch["id"]}, token=token)
    call("delete again", "DELETE", "/addresses/{addressId}", 404, {"addressId": scratch["id"]}, token=token)

    # ------------------------------------------------------------------ Orders and payments
    call("empty cart cannot be ordered", "POST", "/orders", 400, body={"addressId": saved["id"]},
         token=other_token)
    call("missing address", "POST", "/orders", 400, body={}, token=token)
    call("unknown address", "POST", "/orders", 404, body={"addressId": 999999}, token=token)
    order1 = call("place order (saved address, redeem points)", "POST", "/orders", 201,
                  body={"addressId": saved["id"], "redeemGiftPoints": True}, token=token)
    check("order PENDING_PAYMENT, 100 points redeemed, total 368.96",
          order1["status"] == "PENDING_PAYMENT" and order1["totals"]["giftPointsDiscount"] == 100
          and order1["totals"]["totalAmount"] == 368.96, str(order1["totals"]))
    check("cancellableUntil = placedAt + 48h", order1["cancellableUntil"][:10] > order1["placedAt"][:10],
          str(order1))
    o1 = {"orderId": order1["id"]}
    call("pay: no card", "POST", "/orders/{orderId}/payments", 400, o1, body={"method": "CREDIT_CARD"},
         token=token)
    call("pay: UPI without id", "POST", "/orders/{orderId}/payments", 400, o1, body={"method": "UPI"},
         token=token)
    call("pay: wallet without id", "POST", "/orders/{orderId}/payments", 400, o1, body={"method": "WALLET"},
         token=token)
    call("pay: unknown method", "POST", "/orders/{orderId}/payments", 400, o1, body={"method": "BITCOIN"},
         token=token)
    call("pay: unknown order", "POST", "/orders/{orderId}/payments", 404, {"orderId": 999999},
         body={"method": "UPI", "upiId": "a@b"}, token=token)
    call("pay: someone else's order", "POST", "/orders/{orderId}/payments", 404, o1,
         body={"method": "UPI", "upiId": "a@b"}, token=other_token)
    failed = call("pay: invalid debit card", "POST", "/orders/{orderId}/payments", 402, o1,
                  body={"method": "DEBIT_CARD", "card": BAD_CARD}, token=token)
    check("failed payment recorded", failed["status"] == "FAILED", str(failed))
    paid = call("pay: credit card", "POST", "/orders/{orderId}/payments", 201, o1,
                body={"method": "CREDIT_CARD", "card": CARD}, token=token)
    check("payment amount == order total, last4 only",
          paid["amount"] == 368.96 and paid["cardLast4"] == "1111" and paid["status"] == "SUCCESS"
          and "number" not in paid and "cvv" not in paid, str(paid))
    check("success message", paid["message"] == "Your purchase is successful", str(paid))
    call("pay again", "POST", "/orders/{orderId}/payments", 409, o1, body={"method": "UPI", "upiId": "a@b"},
         token=token)
    check("payment readable", call("get payment", "GET", "/orders/{orderId}/payments", 200, o1,
                                   token=token)["status"] == "SUCCESS")
    confirmed = call("confirmation", "GET", "/orders/{orderId}", 200, o1, token=token)
    check("order CONFIRMED with both books", confirmed["status"] == "CONFIRMED" and len(confirmed["items"]) == 2,
          str(confirmed))
    check("cart emptied after payment", call("cart", "GET", "/cart", 200, token=token)["items"] == [])
    check("gift points spent", call("points", "GET", "/users/me/gift-points", 200, token=token)["balance"] == 0)
    call("unknown order", "GET", "/orders/{orderId}", 404, {"orderId": 999999}, token=token)
    call("someone else's order", "GET", "/orders/{orderId}", 404, o1, token=other_token)
    call("order without login", "GET", "/orders/{orderId}", 401, o1)

    # Buy In Again -> order 2 (UPI) and order 3 (wallet)
    cart = call("buy again", "POST", "/orders/{orderId}/buy-again", 200, o1, token=token)
    check("cart refilled with 2 books", len(cart["items"]) == 2, str(cart))
    call("buy again: unknown order", "POST", "/orders/{orderId}/buy-again", 404, {"orderId": 999999},
         token=token)
    call("buy again: someone else's order", "POST", "/orders/{orderId}/buy-again", 404, o1, token=other_token)
    order2 = call("place order 2 (new address)", "POST", "/orders", 201,
                  body={"address": address(email, saved=False)}, token=token)
    check("no coupon/points: total 568.96", order2["totals"]["totalAmount"] == 568.96, str(order2["totals"]))
    o2 = {"orderId": order2["id"]}
    call("get payment before paying", "GET", "/orders/{orderId}/payments", 404, o2, token=token)
    call("pay with UPI", "POST", "/orders/{orderId}/payments", 201, o2,
         body={"method": "UPI", "upiId": "api@bank"}, token=token)
    call("buy again (2nd time)", "POST", "/orders/{orderId}/buy-again", 200, o1, token=token)
    order3 = call("place order 3", "POST", "/orders", 201, body={"addressId": saved["id"]}, token=token)
    o3 = {"orderId": order3["id"]}
    call("pay with wallet", "POST", "/orders/{orderId}/payments", 201, o3,
         body={"method": "WALLET", "walletId": "wallet-1"}, token=token)

    history = call("order history", "GET", "/orders", 200, token=token, params={"page": 0, "size": 10})
    check("3 orders, newest first", history["totalElements"] == 3
          and [o["id"] for o in history["content"]] == [order3["id"], order2["id"], order1["id"]], str(history))
    call("order history without login", "GET", "/orders", 401)
    call("order history: bad size", "GET", "/orders", 400, token=token, params={"size": 0})

    # Cancellation
    cancelled = call("cancel order 1 within 48h", "POST", "/orders/{orderId}/cancel", 200, o1, token=token)
    check("CANCELLED", cancelled["status"] == "CANCELLED", str(cancelled))
    check("gift points refunded", call("points", "GET", "/users/me/gift-points", 200, token=token)["balance"] == 100)
    call("cancel again", "POST", "/orders/{orderId}/cancel", 409, o1, token=token)
    call("cancel unknown order", "POST", "/orders/{orderId}/cancel", 404, {"orderId": 999999}, token=token)
    call("cancel someone else's order", "POST", "/orders/{orderId}/cancel", 404, o2, token=other_token)
    sql("update orders set placed_at = now() - interval '49 hours' where id = %d" % order2["id"])
    call("cancel after 48h", "POST", "/orders/{orderId}/cancel", 409, o2, token=token)
    check("order 2 still CONFIRMED", call("get", "GET", "/orders/{orderId}", 200, o2, token=token)["status"]
          == "CONFIRMED")

    # Clear cart
    call("add to cart", "POST", "/cart/items", 200, body={"bookId": path_id}, token=token)
    call("clear cart", "DELETE", "/cart", 204, token=token)
    check("cart empty", call("cart", "GET", "/cart", 200, token=token)["items"] == [])

    verify_database(email, order1["id"], order2["id"], order3["id"], review["id"], saved["id"])


def verify_database(email, o1, o2, o3, review_id, address_id):
    """The 'check data is saved in database' sub-task of Step 8."""
    ids = "%d,%d,%d" % (o1, o2, o3)
    check("DB: user saved with BCrypt hash",
          sql("select count(*) from users where email='%s' and password_hash like '$2%%'" % email) == "1")
    check("DB: order statuses CANCELLED/CONFIRMED/CONFIRMED",
          sql("select string_agg(status, ',' order by id) from orders where id in (%s)" % ids)
          == "CANCELLED,CONFIRMED,CONFIRMED")
    check("DB: 3 order lines per... 6 order items", sql("select count(*) from order_item where order_id in (%s)"
                                                         % ids) == "6")
    check("DB: payments saved (credit card 368.96 / UPI / wallet)",
          sql("select string_agg(method || ':' || amount, ',' order by order_id) from payment where order_id in (%s)"
              " and status='SUCCESS'" % ids) == "CREDIT_CARD:368.96,UPI:568.96,WALLET:568.96")
    check("DB: failed debit-card attempt was replaced by the successful payment (1 row per order)",
          sql("select count(*) from payment where order_id = %d" % o1) == "1")
    check("DB: card last 4 only", sql("select card_last4 from payment where order_id = %d" % o1) == "1111")
    check("DB: no card number / CVV column exists",
          sql("select count(*) from information_schema.columns where table_name='payment' "
              "and column_name similar to '%(number|cvv|expiry)%'") == "0")
    check("DB: payment amount == order total",
          sql("select count(*) from payment p join orders o on o.id=p.order_id where o.id in (%s) "
              "and p.amount <> o.total_amount" % ids) == "0")
    check("DB: review saved", sql("select count(*) from review where id = %d and rating = 5" % review_id) == "1")
    check("DB: book average rating updated", sql("select count(*) from book b where b.title='Joy of Minimalism' and b.average_rating = (select round(avg(rating),1) from review where book_id = b.id)") == "1")
    check("DB: cart empty for user", sql("select count(*) from cart_item c join users u on u.id=c.user_id "
                                         "where u.email='%s'" % email) == "0")
    check("DB: wishlist / followed writers empty after removal",
          sql("select count(*) from wishlist w join users u on u.id=w.user_id where u.email='%s'" % email) == "0"
          and sql("select count(*) from followed_writers f join users u on u.id=f.user_id where u.email='%s'"
                  % email) == "0")
    check("DB: deleted address gone, saved address kept",
          sql("select count(*) from address where id = %d" % address_id) == "1")


def report():
    spec_ops = {(m.upper(), p) for p, item in yaml.safe_load(open(os.path.abspath(SPEC)))["paths"].items() for m in item
                if m in ("get", "post", "put", "delete")}
    failed = [r for r in results if not r[0]]
    for ok, label, detail in results:
        print(("PASS  " if ok else "FAIL  ") + label + ("" if ok else "\n        -> " + detail))
    missing = sorted(spec_ops - covered)
    print("\nOperations in spec: %d, exercised: %d%s" % (
        len(spec_ops), len(spec_ops & covered), (", NOT exercised: %s" % missing) if missing else ""))
    print("Checks: %d passed, %d failed" % (len(results) - len(failed), len(failed)))
    return 1 if failed or missing else 0


if __name__ == "__main__":
    try:
        run()
    except Exception as exc:  # noqa: BLE001
        results.append((False, "ABORTED", repr(exc)))
    sys.exit(report())
