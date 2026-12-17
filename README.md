# SearchDB

[简体中文](README.zh-CN.md) · v0.3.0

SearchDB is a lightweight full-text search engine built with Java 21 and PostgreSQL. Run the same query three ways to see how an inverted index finds matching documents and how BM25 changes their order.

![SearchDB desktop showing four BM25 results for database index](docs/searchdb.png)

## One query, three search modes

Search for `database index` in the included 20-document dataset. All three modes require both words, even if one appears in the title and the other in the body.

| Mode | How it works | Document IDs in display order |
| --- | --- | --- |
| SQL search | PostgreSQL matches whole tokens in normalized text. | 1, 3, 7, 20 |
| Inverted index | Java looks up each term and intersects sorted document lists with two pointers. | 1, 3, 7, 20 |
| BM25 ranking | Java scores the matches using term frequency, term rarity and document length, then keeps the top K in a min-heap. | 1, 7, 20, 3 |

The tokenizer lowercases text and extracts runs of ASCII letters and digits. Queries accept up to 8 distinct terms. Repeated terms count once. Equal BM25 scores are ordered by ascending document ID.

**Current limitation** — Both the CLI and desktop app rebuild the in-memory index from PostgreSQL for each index-based search. On larger datasets, loading and indexing can dominate query time.

## Quick start

Install JDK 21, Maven, PostgreSQL 16+ and its command-line tools. The examples use PowerShell 7 and a local PostgreSQL server with password authentication.

```powershell
git clone https://github.com/LeyuLeyuWang/SearchDB.git
cd SearchDB
mvn package
```

Create a dedicated database and user. The first command prompts you to choose a password for the new user. Replace `postgres` if your administrator role has a different name.

```powershell
createuser -h 127.0.0.1 -U postgres --pwprompt searchdb
createdb -h 127.0.0.1 -U postgres --owner=searchdb searchdb
psql -h 127.0.0.1 -U searchdb -d searchdb -W -v ON_ERROR_STOP=1 -f sql/schema_v0.1.sql
```

Set the connection details in the same terminal. Import the sample data **once** because each import appends rows. Then launch the Swing desktop app.

```powershell
$env:DB_URL = 'jdbc:postgresql://127.0.0.1:5432/searchdb'
$env:DB_USER = 'searchdb'
$env:DB_PASSWORD = Read-Host 'PostgreSQL password' -MaskInput
java -jar target/searchdb.jar import --file=data/fixtures.tsv
java -jar target/searchdb.jar gui
```

The importer should print `Imported 20 documents.` To use your own documents, prepare a UTF-8 TSV file with a header row containing `title` and `content`, separated by a tab. Use one line per document.

## Command line

```powershell
# SQL search
java -jar target/searchdb.jar search --mode=naive --query="database index"

# Inverted index, ordered by document ID
java -jar target/searchdb.jar search --mode=custom --ranking=id --query="database index"

# BM25 with a per-term score breakdown
java -jar target/searchdb.jar search --mode=custom --query="database index" --topK=2 --explain-score
```

The last command returns the two highest-scoring documents and writes each term's frequency, document frequency and score contribution to standard error.

```text
1   Database Index Basics   3.356232
7   Database, index!        2.816444
```

The CLI defaults to SQL search and 10 results. Set `--topK` from 1 to 100.

## Tests and performance

```powershell
# Unit tests without a database
mvn test

# Full suite including PostgreSQL integration tests and the Top-K experiment
mvn '-Dsearchdb.integration=true' '-Dsearchdb.topkExperiment=true' test

# Top-K experiment alone, without a database
mvn '-Dsearchdb.topkExperiment=true' '-Dtest=TopKSelectorTest' test
```

The integration tests use a temporary table and require the connection settings above. They compare the sets of matching document IDs across all three modes for 100 reproducible queries.

In the [Top-K experiment](src/test/java/searchdb/rank/TopKSelectorTest.java), selecting 10 results from 10,000 already-scored candidates produced the same results as a full sort with **91% fewer comparisons** (10,446 versus 120,392). This measurement covers selection only. It excludes database reads, index construction, scoring and UI time.

## Explore the implementation

- [IndexBuilder](src/main/java/searchdb/index/IndexBuilder.java) builds term-to-document lists and records word frequencies.
- [Intersections](src/main/java/searchdb/index/Intersections.java) finds documents shared by sorted lists.
- [BM25Scorer](src/main/java/searchdb/rank/BM25Scorer.java) computes and explains relevance scores.
- [TopKSelector](src/main/java/searchdb/rank/TopKSelector.java) keeps the best K results using Java's PriorityQueue.
- [Chinese documentation](README.zh-CN.md) includes design notes and the version roadmap.
