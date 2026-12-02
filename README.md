# Pet-tamagochi

> 這是一個跟隨現實時間的電子寵物專案
> test test testtest test 

## 🏗️ 專案架構

```
pet-tamagochi/
├── src/main/java/com/template/
│   ├── Main.java                    ← 程式入口
│   ├── config/
│   │   └── DatabaseConfig.java      ← JDBC 連線設定
│   ├── model/
│   │   ├── User.java                ← 使用者
│   │   ├── Pet.java                 ← 寵物（蛋 → BABY → ... → RUNAWAY）
│   │   └── PetSpecies.java          ← 寵物物種（孵化池）
│   ├── dao/
│   │   ├── UserDAO.java             ← 使用者 CRUD
│   │   ├── PetDAO.java              ← 寵物 CRUD、互動紀錄
│   │   └── PetSpeciesDAO.java       ← 物種查詢
│   ├── service/
│   │   └── PetService.java          ← 核心業務邏輯：離線衰減、加權隨機孵化
│   └── view/
│       └── MainView.java            ← CLI 選單
├── sql/
│   ├── schema.sql                   ← 建立 users 表 + 種子帳號
│   └── init.sql                     ← 建立 pets / pet_species / interaction_logs
├── run.sh                           ← Mac/Linux 一鍵執行
└── run.bat                          ← Windows 一鍵執行
```

## 🚀 如何使用

### 1. 建立資料庫

```bash
# 建立 PostgreSQL 資料庫（Docker 方式）
docker run -d --name pet-tamagochi -p 1112:5432 \
  -e POSTGRES_PASSWORD=tamagochi \
  -e POSTGRES_DB=pet-tamagochi \
  postgres:16

# 匯入資料表（順序不能顛倒：pets 的外鍵要先有 users 表）
psql -U postgres -h localhost -p 1112 -d pet-tamagochi -f sql/schema.sql
psql -U postgres -h localhost -p 1112 -d pet-tamagochi -f sql/init.sql
```

### 2. 編譯 & 執行

```bash
chmod +x run.sh
./run.sh
```

### 3. 測試帳號

| 帳號 | 密碼 | 角色 |
|------|------|------|
| admin | admin | 管理者 |
| demo | demo | 一般使用者 |

## 📐 架構說明

```
View（畫面）  →  Service（邏輯）  →  DAO（資料庫）  →  PostgreSQL
  ↑ Scanner         ↑ 驗證/判斷         ↑ SQL/JDBC
  ↓ println         ↓ 回傳結果         ↓ 回傳 Model
```

### 各層職責

| 層 | 職責 | 可以做 | 不能做 |
|----|------|--------|--------|
| **View** | 使用者互動 | Scanner / println / 選單 | 寫 SQL |
| **Service** | 業務邏輯 | 驗證 / 計算 / 呼叫 DAO | 碰 Scanner |
| **DAO** | 資料存取 | SQL / JDBC / 回傳 Model | 業務判斷 |
| **Model** | 資料結構 | 屬性 / Getter / 業務方法 | 碰資料庫 |

## 🎮 玩法

1. 註冊/登入後，第一次進來會先孵一顆蛋（`stage = EGG`）
2. 對蛋執行「餵食」會觸發**加權隨機孵化**（COMMON 70% / RARE 25% / LEGENDARY 5%），決定寵物物種
3. 每次登入都會先計算「上次互動時間」到「現在」經過了幾小時，依離線時數做**帶隨機性的狀態衰減**（多數時候照正常公式扣血，少數機率額外變好或變糟）
4. 飽食度跟心情同時歸零，寵物會進入 `RUNAWAY`（離家出走），之後無法再互動

想快速展示離線效果，可以直接把資料庫裡的時間往回調：

```sql
UPDATE pets SET last_interact_at = NOW() - INTERVAL '30 hours' WHERE name = '寵物名稱';
```

重新登入就能看到衰減跟隨機事件。

## 📊 類別圖（Mermaid）

```mermaid
classDiagram
    class User {
        -int id
        -String username
        -String role
        +isAdmin() boolean
    }
    class Pet {
        -int id
        -int ownerId
        -Integer speciesId
        -String name
        -String stage
        -int hunger
        -int mood
        +isEgg() boolean
        +isRunaway() boolean
    }
    class PetSpecies {
        -int id
        -String name
        -String icon
        -String rarity
    }
    class UserDAO {
        +register() int
        +login() User
    }
    class PetDAO {
        +insert() int
        +findActiveByOwner() Pet
        +hatch() boolean
        +updateStats() boolean
        +log() void
    }
    class PetSpeciesDAO {
        +findByRarity() List~PetSpecies~
    }
    class PetService {
        +createEgg() Pet
        +applyOfflineDecay() List~String~
        +feed() PetSpecies
        +bathe() void
        +play() void
    }
    class MainView {
        -Scanner scanner
        -User currentUser
        -Pet currentPet
        +start() void
    }

    Pet --> PetSpecies
    MainView --> PetService
    PetService --> PetDAO
    PetService --> PetSpeciesDAO
    MainView --> UserDAO
    PetDAO ..> Pet : creates
    UserDAO ..> User : creates
```

## 📊 ERD（Mermaid）

```mermaid
erDiagram
    users ||--o{ pets : owns
    pet_species ||--o{ pets : hatches_into
    pets ||--o{ interaction_logs : has

    users {
        int id PK
        string username UK
        string password_hash
        string role
    }
    pet_species {
        int id PK
        string name
        string icon
        string rarity
    }
    pets {
        int id PK
        int owner_id FK
        int species_id FK
        string name
        string stage
        int hunger
        int mood
        timestamp last_interact_at
    }
    interaction_logs {
        int id PK
        int pet_id FK
        string action
        string note
    }
```

---

## Demo

![demo1](./doc/images/demo.png)