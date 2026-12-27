FTB Quests configuration for **Chapter of Meteor: New Horizon** (`config/ftbquests/quests/`).

> **Note**: `tools/generate_ftbquests.py` has been permanently sealed (write logic removed). Edit individual `.snbt` files under `chapters/` directly, preserve existing 16-char uppercase hex IDs, keep new IDs starting with `0`–`7`, sync the full `config/ftbquests/quests/` folder to the client (clearing any stale client `quests/lang/` cache), and verify with `python3 tools/validate_ftbquests.py` (or `python3 tools/generate_ftbquests.py --check`).

## Chapter Groups & Display Order

### 主线任务 (`group: "00D8BCA6BBC1F065"`)
- `01_primary_steel.snbt` (`order_index: 0`) — **小学：荒野与钢铁**：18 个任务
- `02_middle_road_to_ae.snbt` (`order_index: 1`) — **初中：蓄能与奥术星网**：35 个任务
- `03_high_quantum_industry.snbt` (`order_index: 2`) — **高中：电力与量子工业**：17 个任务
- `04_uni_authority_era.snbt` (`order_index: 3`) — **大学：权能纪元**：18 个任务
- `05_grad_infinity.snbt` (`order_index: 4`) — **研究生：无尽余晖**：10 个任务
- `06_phd_new_horizon.snbt` (`order_index: 5`) — **博士：新视野**：13 个任务
- `07_postdoc_certificate.snbt` (`order_index: 6`) — **博士后：终极授证**：1 个任务
- `08_credits.snbt` (`order_index: 7`) — **鸣谢名单**：2 个任务

### 科技支线 (`group: "48E17BA57CB27ADB"`)
- `10_storage_and_tools.snbt` (`order_index: 7`) — **实用仓储与生存工具**：26 个任务
- `11_pneumatic_advanced.snbt` (`order_index: 8`) — **气动进阶：无人机与装配线**：15 个任务
- `12_oritech.snbt` (`order_index: 9`) — **Oritech：另一条工业线**：38 个任务
- `13_starlight_greenhouse.snbt` (`order_index: 10`) — **星穹温室与神秘农业**：22 个任务
- `12_logistics.snbt` (`order_index: 11`) — **物流管网与调度**：16 个任务
- `16_create.snbt` (`order_index: 15`) — **机械动力：齿轮与精酿产线**：29 个任务
- `17_mekanism.snbt` (`order_index: 16`) — **通用机械：化工、倍矿与核电**：33 个任务

### 魔法与探索 (`group: "552D27335CDA8FE3"`)
- `13_ars_nouveau.snbt` (`order_index: 12`) — **新生魔艺：进阶施法**：27 个任务
- `14_botania.snbt` (`order_index: 13`) — **植物魔法：花语与魔力**：27 个任务
- `15_relics_and_wonders.snbt` (`order_index: 14`) — **星外奇物与遗迹探索**：24 个任务
- `18_occultism.snbt` (`order_index: 17`) — **神秘学与魔灵工程**：13 个任务
- `19_neovitae.snbt` (`order_index: 18`) — **命血祭坛与灵质锻造**：12 个任务

Total: **396** quests across **20** chapters in 3 chapter groups.
