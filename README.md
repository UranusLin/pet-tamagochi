# Pet Tamagochi｜用 Java 與 PostgreSQL 養一隻電子寵物

大數 AI 後端工程師必修課的期末示範專題。玩家在終端機註冊、領蛋、孵化和照顧寵物。關掉程式再登入，寵物和互動紀錄都還在，離開的時間也會影響牠的狀態。

**課堂導讀**　先跑一次「餵食」：同一個選項，對蛋會孵化，對已孵化的寵物則會增加飽食度。接著從選單一路讀到資料表，看這次操作如何同時保存寵物狀態與互動紀錄。

## 第一次用 Maven

以前用 `javac` 編譯、用 `java` 執行，連 PostgreSQL 時還要讓 Java 找到 JDBC 驅動程式的 JAR 檔。這次我把驅動版本和程式進入點寫在專案的 `pom.xml`。Maven 會照這份設定下載套件、呼叫 Java 編譯器。這樣全班拿到同一份專案，就會用到同一版驅動程式。

### 先確認自己的電腦能編譯

1. 安裝 **JDK 17 或更新版**，開終端機輸入 `javac -version`，確認找得到編譯器。
2. 輸入 `mvn -v`。看到 `Apache Maven` 和 `Java version` 兩行，確認 Java 版本至少是 17，就可以往下做。若找不到 `mvn`，Mac 已有 Homebrew 的同學可用 `brew install maven`，Ubuntu 可用 `sudo apt install maven`。Windows 可下載 Binary zip，解壓縮後把裡面的 `bin` 資料夾加到使用者的 `Path`，重新開 PowerShell 再試一次。[Maven 官方安裝說明與下載入口](https://maven.apache.org/install.html)
3. 在放有 `pom.xml` 的專案目錄執行 `mvn compile`。第一次會連網下載套件。看到 `BUILD SUCCESS` 後，打開 `target/classes/com/template/`，會找到剛編好的 `Main.class`。**這一步就算還沒開 PostgreSQL 也做得完。**

### 用這個專案看懂三個指令

| 想做的事 | 指令 | 會看到什麼 |
|---|---|---|
| 確認剛改的 Java 程式編得過 | `mvn compile` | 編譯 `src/main/java`，產生的 `.class` 放在 `target/classes`。 |
| 確認程式行為，例如寵物離線多久才扣飽食度 | `mvn test` | 編譯並執行單元測試。看結尾的 `Failures` 和 `Errors`，兩個都應該是 0。 |
| 開始養寵物 | Mac / Linux 用 `./run.sh`，Windows 用 `.\run.bat` | 腳本最後執行 `mvn -q compile exec:java`。`-q` 讓畫面少印一些建置訊息，`exec:java` 會啟動 `com.template.Main`，接著程式才會連資料庫。 |

**課堂小練習**　打開 [pom.xml](pom.xml)，在 `dependencies` 裡找找看：哪一個套件讓 JDBC 能連 PostgreSQL？哪一個有 `<scope>test</scope>`，只在測試時用？改完餵食或陪玩的規則後，用上表選一個指令驗證自己的修改。

## 第一次執行

完成上面的編譯後，接著準備資料庫。第一次建課堂資料庫的同學可以用 Docker Compose，在專案目錄執行下列指令。已有上一版資料的同學直接看「已有上一版的課堂資料庫」。

**macOS / Linux（zsh 或 bash）**

```sh
# 輸入你自己選的本機資料庫密碼，按 Enter。請記住這組密碼。
read -rs PET_DB_PASSWORD
export PET_DB_PASSWORD
docker compose up -d --wait
./run.sh
```

**Windows（PowerShell 7.1+）**

```powershell
$env:PET_DB_PASSWORD = Read-Host "本機資料庫密碼" -MaskInput
docker compose up -d --wait
.\run.bat
```

第一次啟動 PostgreSQL 時，Compose 會依序載入 [建表 SQL](sql/schema.sql) 與 [四筆物種資料](sql/init.sql)。看到帳號選單後選「註冊」，這是玩家帳號，密碼由玩家自訂。下課用 `docker compose stop` 關閉資料庫。下次開新終端機時，輸入同一組資料庫密碼，再執行上面的啟動指令即可接續。

### 在 IntelliJ 直接按 ▶

資料庫啟動後，打開 [Main.java](src/main/java/com/template/Main.java)，按 `main` 方法左邊的綠色 ▶，選 **Run 'Main.main()'**。登入選單會出現在下方的 Run 視窗，點進去就能輸入選項。

第一次用 IntelliJ 開這份專案時，可以開啟根目錄的 `pom.xml` 當作專案，讓 IDE 載入 JDBC 套件。若密碼原本只在 Terminal 用 `export` 設定，請依下方說明把密碼存進專案的 `.pgpass`，或在 Run Configuration 的 Environment variables 設定 `PET_DB_PASSWORD`。使用密碼檔時，Working directory 要指向放有 `pom.xml` 的專案根目錄（`$PROJECT_DIR$`）。

### 已有上一版的課堂資料庫

沿用現有 PostgreSQL 和原來的登入資料，依序在該資料庫執行兩個 SQL 檔。以下以舊 README 建立的資料庫為例，`psql` 會在需要時提示輸入密碼。

```sh
psql -h localhost -p 1112 -U postgres -d pet-tamagochi -v ON_ERROR_STOP=1 -f sql/schema.sql -f sql/init.sql
```

若你沿用本專案的 Compose 資料卷，可以直接在容器裡更新。先照第一次執行的步驟設定原本的資料庫密碼，等資料庫啟動後執行：

```sh
docker compose exec -T db psql -U postgres -d pet-tamagochi -v ON_ERROR_STOP=1 -f /docker-entrypoint-initdb.d/01-schema.sql -f /docker-entrypoint-initdb.d/02-init.sql
```

設定 `PET_DB_PASSWORD` 為原本的資料庫密碼，直接執行啟動腳本。腳本預設連到 `jdbc:postgresql://localhost:1112/pet-tamagochi`，帳號為 `postgres`。不同位置或角色可透過 `PET_DB_URL` 和 `PET_DB_USER` 指定。兩個 SQL 檔都可重跑，會保留既有玩家、寵物、物種 ID 與紀錄。舊版玩家第一次成功登入後，程式會更新其密碼雜湊。

如果 PostgreSQL 已經在跑，希望下次開終端機就能直接執行 `./run.sh`，可以在專案根目錄放一份 `.pgpass`。macOS / Linux 第一次建檔可執行 `(umask 077 && touch .pgpass)`，用編輯器填入下面這一行，把最後一欄換成自己的資料庫密碼。密碼裡的冒號寫成 `\:`，反斜線寫成 `\\`。

```text
localhost:1112:pet-tamagochi:postgres:你的資料庫密碼
```

這份檔案只留在本機，Git 會略過它。從 IntelliJ 或啟動腳本進入程式，Java 都會讀取相同的連線設定。已指定 `PGPASSFILE` 時會沿用原來的檔案，已設定 `PET_DB_PASSWORD` 時會優先使用該密碼。新建 Compose 資料庫時，仍需照「第一次執行」設定密碼。

| 啟動時遇到的情況 | 檢查方式 |
|---|---|
| `mvn` 指令找不到，或編譯時顯示 release 17 不支援 | 安裝 Maven 與 JDK，重新開終端機，檢查 `mvn -v` 顯示的 Java home。 |
| Docker 說 1112 已被使用 | 已有課堂資料可沿用上一節。另開教學資料庫時，用下方指令換埠後再啟動 Compose 和程式。 |
| 連線失敗、找不到資料表、物種池為空 | 檢查 `docker compose ps`、目前終端機的連線設定，以及兩個 SQL 檔是否已在同一個資料庫執行。Docker 的初始化腳本只在全新資料卷執行。 |

如果原本的課堂資料庫在 1112，錯誤訊息卻顯示 `localhost:1113`，先前設定的 `PET_DB_URL` 可能還留在這個終端機。macOS / Linux 可以用 `env -u PET_DB_URL ./run.sh` 試一次。這個指令只讓這次啟動使用預設網址。

只有要另外開一個使用 1113 埠的資料庫時，才在同一個終端機設定下面兩個變數，然後啟動 Compose 和程式。

```sh
# macOS / Linux
export PET_DB_PORT=1113
export PET_DB_URL=jdbc:postgresql://localhost:1113/pet-tamagochi
```

```powershell
# Windows PowerShell
$env:PET_DB_PORT = "1113"
$env:PET_DB_URL = "jdbc:postgresql://localhost:1113/pet-tamagochi"
```

## 五分鐘課堂 Demo

| 步驟 | 終端機操作 | 請學生觀察 |
|---|---|---|
| 1 | 註冊、登入，選 7 建立新蛋，取名「豆豆」 | **Create**：一筆寵物有飼主，物種欄位暫時是 `NULL`。 |
| 2 | 餵食孵化，查看互動紀錄 | **Read**：畫面顯示抽到的物種，紀錄顯示「孵化」，SQL 讀到 `HATCH`。 |
| 3 | 依序再餵食（1）、洗澡（2）、陪玩（3），然後改名（4） | **Update**：數值可以補滿，剛孵出的寵物仍是寶寶。看選單上的成長條件，登出再登入，確認進度還在。 |
| 4 | 選刪除，先輸入不相符的名字，再以目前名字確認 | **Delete**：第一次保留資料。確認後刪除這隻寵物，其互動紀錄依外鍵一起刪除，玩家可以再領蛋。 |

在另一個終端機（同樣設定資料庫環境變數）用 `docker compose exec db psql -U postgres -d pet-tamagochi` 進入 SQL。於步驟 2 或 3 執行以下查詢；將帳號換成你剛剛註冊的帳號。

```sql
SELECT p.id, p.name, p.stage, s.name AS species, p.hunger, p.mood, l.action
FROM users u
JOIN pets p ON p.owner_id = u.id
LEFT JOIN pet_species s ON s.id = p.species_id
LEFT JOIN interaction_logs l ON l.pet_id = p.id
WHERE u.username = '你的帳號'
ORDER BY p.id DESC, l.id DESC;
```

請學生解釋兩個 `LEFT JOIN`：一顆剛領的蛋還沒有物種，也沒有任何互動紀錄，但查詢仍要顯示它。

## 一次餵食經過哪些檔案？

| 層 | 從這裡讀起 | 這一層回答的問題 |
|---|---|---|
| View | [MainView.java](src/main/java/com/template/view/MainView.java) | 玩家選了什麼？這次操作怎麼呈現？ |
| Service | [PetService.java](src/main/java/com/template/service/PetService.java) | 讀取哪位飼主的哪隻寵物？哪些資料要一起成功？ |
| Model | [Pet.java](src/main/java/com/template/model/Pet.java) | 一顆蛋能做什麼？餵食後的數值和階段如何改變？ |
| DAO | [PetDAO.java](src/main/java/com/template/dao/PetDAO.java) | SQL 要鎖定、讀取或寫入哪些列？JDBC 資源何時關閉？ |

```mermaid
classDiagram
    MainView --> AccountService
    AccountService --> UserDAO
    MainView --> PetService
    PetService --> PetDAO
    PetDAO --> PetSpeciesDAO
    PetService ..> Pet
    Pet --> PetSpecies
    PetDAO ..> Pet
    UserDAO ..> User
```

```mermaid
erDiagram
    users ||--o{ pets : owns
    pet_species |o--o{ pets : identifies
    pets ||--o{ interaction_logs : records
    users {
        int id PK
        varchar username UK
        varchar password_hash
    }
    pet_species {
        int id PK
        varchar name
        varchar rarity
    }
    pets {
        int id PK
        int owner_id FK
        int species_id FK
        varchar name
        varchar stage
        int hunger
        int mood
        timestamp last_interact_at
        timestamp stage_started_at
    }
    interaction_logs {
        int id PK
        int pet_id FK
        varchar action
        text note
        timestamp created_at
    }
```

追交易時，可以在 `PetDAO.inTransaction` 下中斷點。它接收 `Transaction<T>` 介面：Service 傳入本次需要執行的操作，DAO 統一管理連線、提交和回滾。兩個終端機同時照顧一隻寵物時，`SELECT ... FOR UPDATE` 會讓第二個操作讀到第一個操作提交後的狀態。

一隻寵物從蛋長成成體時，資料庫的 `pets.id` 一直相同。用一個 `Pet` 搭配階段表示這個生命週期，物種是孵化後才有的關聯。索引 `pets(owner_id, id DESC)` 支援依飼主找寵物，`interaction_logs(pet_id, created_at DESC NULLS LAST, id DESC)` 支援查單隻寵物最近的紀錄。

### 養成規則

- 新蛋的飽食度與心情各為 80。第一次餵食依序抽稀有度及該等級的物種，普通 70%、稀有 25%、傳說 5%。抽到的物種跟著寵物存回資料庫。
- 孵化後餵食加 20 飽食度，洗澡加 10 心情，陪玩加 15 心情，兩種數值最高各為 100。
- 剛孵化是寶寶（`BABY`）。養滿 **24 小時**後，餵食、洗澡或陪玩，只要這次照顧後飽食度和心情都達 90，就會長成幼體（`CHILD`）。從成為幼體那一刻再養滿 **48 小時**，照顧後兩項都到 100，才會成為成體（`ADULT`）。例如週一早上九點孵化，最快週二早上九點長成幼體、週四早上九點長成成體。
- 資料庫用 `stage_started_at` 記錄進入目前階段的時間。重新登入會接著算，普通照顧也不會把時間歸零。舊資料第一次更新時，以原本的最後互動時間起算；原有階段和升階紀錄都會保留。
- 離線時間以完整小時計算。每小時有 10% 機率找到食物（飽食度 +2～5），15% 機率感到不安（心情 −5～9），其餘情況飽食度 −5、心情 −3。單次最多模擬 168 小時，讓長期未登入的帳號也能立即回到選單。
- 已孵化的寵物在兩項數值同時歸零時進入 `RUNAWAY`。蛋不會離家出走。

上課想示範「還差一點」和「剛好滿一天」的差別，可以打開成長規則測試，在 IntelliJ 按測試旁邊的 ▶，或執行 `mvn -Dtest=PetRulesTest test`。測試直接指定孵化和照顧的時間，課堂資料庫裡的寵物仍照原來的時間長大。[PetRulesTest.java](src/test/java/com/template/service/PetRulesTest.java)

## 七步驟修改練習：新增「梳毛」

從「玩家可以幫已孵化的寵物梳毛，使心情增加 8，並在互動紀錄看見這次照顧」開始。用一個小功能練完整條路徑。

1. **拆需求。** 圈出名詞「玩家、寵物、紀錄」與動詞「梳毛」。寫下驗收例：心情 95 會變成 100，對蛋操作則維持原狀。
2. **開分支。** 執行 `git switch -c exercise/groom-pet`。用 `git log --oneline --graph -8` 觀察講師示範如何分批提交。
3. **找資料限制。** 在 schema 找到互動紀錄的 `action` 檢查條件，加入 `GROOM`。若沿用已有的練習資料庫，另寫 `ALTER TABLE` 更新既有條件；`CREATE TABLE IF NOT EXISTS` 只會建立新表。
4. **定義模型行為。** 從「洗澡」追到修改心情的地方，先寫出正常值、上限和蛋的測試，再讓新行為通過。
5. **串起 Service 與 DAO。** 讓梳毛沿用照顧交易。同一個連線保存新心情和 `GROOM` 紀錄，任一步驟失敗都回滾。
6. **接上選單。** 在已孵化的寵物選單加入梳毛；重新登入、操作一次，用歷史紀錄與 SQL 各查一次結果。
7. **提交與發表。** 跑下方測試，分別提交功能與驗證。在 demo 指出哪一層負責限制心情、哪一層保證資料一致，並展示一次被拒絕的操作。

### 換成自己的題目

選「圖書借閱」的同學可以照同樣七步驟開工，先完成一條借還流程：

| 步驟 | 在新題目裡練習什麼 |
|---|---|
| 1 拆需求 | 從「讀者借走一本可借的書，歸還後又能借」圈出讀者、書、借閱紀錄和狀態變化。 |
| 2 開分支 | 建立 `feat/book-loans`，先把借閱與歸還的驗收例寫進 README。 |
| 3 設計資料表 | 設計 `readers`、`books`、`loans`；每筆借閱用兩個外鍵連到讀者與書，歸還時間可以是 `NULL`。 |
| 4 定義模型 | 把核心物件換成 `Book`，用 `Loan` 描述借出與歸還。在測試中驗證一本借出的書不能重複借。 |
| 5 實作資料存取與交易 | `BookDAO` 負責書籍 CRUD，`LoanService` 在同一交易鎖定書籍、確認可借並寫入借閱紀錄。 |
| 6 接入選單 | 把飼養選單換成新增書籍、查詢、改書名、刪除、借出與歸還，讓使用者直接操作核心流程。 |
| 7 驗證、提交與發表 | 用兩位讀者嘗試借同一本書，展示重複借閱如何被拒絕，以及歸還後如何再借。 |

## 驗證與 AI 協作討論

```sh
mvn test                    # 不需要資料庫的測試

# 以下範例沿用 Compose 與先前設定的 PET_DB_PASSWORD（macOS / Linux）。
export PET_DB_URL="${PET_DB_URL:-jdbc:postgresql://localhost:${PET_DB_PORT:-1112}/pet-tamagochi}"
export PET_DB_USER="${PET_DB_USER:-postgres}"
mvn -Ppostgres-it verify    # 單元測試 + 真實 PostgreSQL + CLI 整合測試
```

PowerShell 使用 `$env:PET_DB_URL` 和 `$env:PET_DB_USER` 設定相同值。整合測試使用的資料庫角色需要建立 schema 的權限。測試會建立獨立的暫用 schema，執行完畢即移除。

用 AI 寫程式時，保留「建議、反例、驗證方式」。這份專案可以帶學生討論兩個從原始版本找出的問題。

| 原始程式可以觀察到的行為 | 設計決定 | 如何驗證 |
|---|---|---|
| 蛋的畫面只顯示「餵食」，但手動輸入洗澡、陪玩的編號仍會進入照顧邏輯。 | 模型檢查階段，畫面同步顯示可用操作。 | 對蛋嘗試陪玩，檢查心情與資料庫紀錄都維持原狀。 |
| 一次餵食由兩條連線分別更新狀態、寫入紀錄。第二次寫入失敗時，玩家可能看到成功，資料庫卻只保存了一半。 | 在同一筆 JDBC 交易完成兩項寫入，提交後才向玩家顯示成功。 | 整合測試讓紀錄寫入失敗，再用另一條連線讀回寵物，確認狀態也已回滾。 |

這次把養成規則和選單分開寫，合起來才發現：蛋一孵出來，畫面竟然印了兩次物種。我回頭看，原來 `Pet` 組了一次狀態文字，`MainView` 又印了一次。最後把排版收回 `MainView`，寵物只管養成規則。上課可以從這個小錯問起：「如果我想把物種和心情放在同一行，現在要去哪個檔案改？」
