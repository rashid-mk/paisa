"""Exercise exported Room DDL and interruption rollback with disposable synthetic data."""
import json
import sqlite3
from pathlib import Path

schema = Path(__file__).resolve().parents[1] / "app/schemas/dev.paisa.Vault/1.json"
tables = json.loads(schema.read_text())["database"]["entities"]
db = sqlite3.connect(":memory:")
for entity in tables:
    db.execute(entity["createSql"].replace("${TABLE_NAME}", entity["tableName"]))
assert {x["tableName"] for x in tables} == {"Tx", "Config", "Processed"}
fields = [x[1] for x in db.execute("PRAGMA table_info(Tx)")]
def record(identifier):
    row = dict.fromkeys(fields, "")
    row.update(id=identifier, date="2026-12-01", type="Expense", account="Cash",
               category="Transport", amount=12550, fee=0, currency="INR", rate="1", time="12:00")
    db.execute("INSERT INTO Tx VALUES (" + ",".join("?" for _ in fields) + ")", tuple(row.values()))

with db:
    record("before")
    db.execute("INSERT INTO Config VALUES(1,'{}')")
try:
    with db:
        record("new")
        db.execute("INSERT INTO Processed VALUES ('new')")
        db.execute("UPDATE Config SET body='changed'")
        record("before")
except sqlite3.IntegrityError:
    pass
else:
    raise AssertionError("duplicate transaction was accepted")
assert db.execute("SELECT id, amount FROM Tx").fetchall() == [("before", 12550)]
assert db.execute("SELECT * FROM Processed").fetchall() == []
assert db.execute("SELECT body FROM Config").fetchone() == ("{}",)
print("Room v1 schema verified. Interrupted synthetic import rolled back all three tables.")
