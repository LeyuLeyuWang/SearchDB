# SearchDB — A Lightweight Full-Text Search Engine

v0.3 使用 Java 21、Maven、PostgreSQL 16+、JDBC 和 JUnit 5。命令行和 Swing 桌面窗口支持 SQL 基线、按 ID 排序的 Java 倒排索引，以及 BM25 相关性排序。

## 运行

在项目根目录执行以下命令。需要 JDK 21、Maven，以及已启动并允许密码连接的 PostgreSQL 16+。以下示例使用 PowerShell 7 和本机 5432 端口。若已有数据库和有权限的账号，直接从建表命令开始，并设置对应的连接参数。 [PostgreSQL Windows 安装入口](https://www.postgresql.org/download/windows/)

**建库与建表**

用 PostgreSQL 管理员创建专用账号和数据库。第一条命令会提示设置新账号密码。若管理员角色名称不同，替换 `postgres`。

```powershell
createuser -h 127.0.0.1 -U postgres --pwprompt searchdb
createdb -h 127.0.0.1 -U postgres --owner=searchdb searchdb
psql -h 127.0.0.1 -U searchdb -d searchdb -W -v ON_ERROR_STOP=1 -f sql/schema_v0.1.sql
```

**配置、构建和导入**

```powershell
$env:DB_URL = 'jdbc:postgresql://127.0.0.1:5432/searchdb'
$env:DB_USER = 'searchdb'
$env:DB_PASSWORD = Read-Host 'PostgreSQL password' -MaskInput
mvn package
java -jar target/searchdb.jar import --file=data/fixtures.tsv
```

预期输出 `Imported 20 documents.`。TSV 使用 UTF-8，第一行是用 Tab 分隔的 `title` 和 `content`。每篇文档占一行，正文可留空。导入以单个事务提交，重复导入会追加新行。使用新建的专用数据库并导入一次可复现以下 ID。

**桌面窗口**

完成上述数据库连接配置后，在同一终端运行：

```powershell
java -jar target/searchdb.jar gui
```

窗口的 **Mode** 一行直接显示 **SQL baseline**、**Inverted index** 和 **BM25 ranking** 三个选项，默认选择 BM25。选好模式和 Top K 后，用预填的 `database index` 点击 **Search** 或按 Enter。表格显示文档 ID 和标题，BM25 模式还显示分数。窗口使用 FlatLaf 浅色主题，查询在后台运行。导入仍使用命令行。

**搜索**

```powershell
java -jar target/searchdb.jar search --mode=naive --query="database index" --topK=10
```

```text
1
3
7
20
```

默认模式为 `naive`，默认 `topK=10`，范围 1–100。查询最多接受 8 个不同的词。大小写统一处理，重复查询词去重，两个词可以分别出现在标题与正文。没有匹配项时输出 `No matches.`。无有效词或参数不合法时退出码为 2。数据库或文件读取错误时退出码为 1。

**Java 内存索引与 BM25**

```powershell
java -jar target/searchdb.jar search --mode=custom --query="database index" --topK=10
java -jar target/searchdb.jar search --mode=custom --query="database index" --topK=2 --explain-score
java -jar target/searchdb.jar search --mode=custom --ranking=id --query="database index" --topK=10
```

自定义模式在每次 CLI 调用中从 PostgreSQL 加载文章并构建内存索引，再批量读取命中标题。默认按 BM25 分数降序排列，同分按 ID 升序，输出列为 ID、标题和分数，以 Tab 分隔。新建数据库只导入一次演示语料时，BM25 返回 ID `1, 7, 20, 3`。第一条输出为：

```text
1	Database Index Basics	3.356232
```

`--explain-score` 在标准错误流逐词输出词频、文档频率和得分贡献。`--ranking=id` 使用 v0.2 的排序和输出方式，结果如下。

```text
1	Database Index Basics
3	Search Techniques
7	Database, index!
20	Storage Index
```

性能实验可在配置数据库后运行 `java -cp target/searchdb.jar searchdb.bench.IndexExperiment`。实验使用独立连接的临时表。测量口径见 v0.2 设计记录。

## 测试

```powershell
mvn test
mvn '-Dsearchdb.integration=true' test
mvn '-Dsearchdb.topkExperiment=true' '-Dtest=TopKSelectorTest' test
```

第一条命令运行无数据库依赖的单元测试。第二条命令还运行 PostgreSQL 集成测试，需要前文的 `DB_URL`、`DB_USER`、`DB_PASSWORD` 和数据库的临时表权限。集成测试在自己的连接上用建表脚本创建临时表并装载语料，关闭连接时由 PostgreSQL 清理。
第三条命令运行固定候选集上的 Top-K 实验，无需数据库。测量方式和结果见 v0.3 设计记录。

## 设计与路线图

- [v0.1 设计记录](docs/v0.1_design.md)
- [v0.2 设计记录](docs/v0.2_design.md)
- [v0.3 设计记录](docs/v0.3_design.md)
- [项目总览与版本路线图](docs/00_项目总览_版本路线图.md)
- [v0.1 SQL 基线需求](docs/01_v0.1_SQL基线.md)
- [v0.2 倒排索引与 AND 查询](docs/02_v0.2_倒排索引与AND查询.md)
- [v0.3 BM25 与 Top-K](docs/03_v0.3_BM25与TopK排名.md)
- [v0.4 位置索引与短语查询](docs/04_v0.4_位置索引与短语查询.md)
- [v0.5 查询优化器](docs/05_v0.5_查询优化器.md)
- [v1.0 PostgreSQL 与性能评测](docs/06_v1.0_PostgreSQL与性能评测.md)
- [v1.1 可选索引持久化](docs/07_v1.1_可选_索引持久化.md)
