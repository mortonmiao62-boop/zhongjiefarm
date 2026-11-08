<script setup lang="ts">
import { computed, nextTick, onActivated, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { useFarmStore } from "../stores/farm";
import { useUserStore } from "../stores/user";
import FarmerNotebook from "../components/FarmerNotebook.vue";
import Icon from "../components/Icon.vue";
import { runs } from "../api/runs";
const emit = defineEmits<{ (e: "login"): void }>();
const farm = useFarmStore(),
  user = useUserStore(),
  route = useRoute(),
  router = useRouter();
const notebook = ref<InstanceType<typeof FarmerNotebook>>(),
  error = ref("");
const tabs = [
  { key: "profile", label: "田块资料" },
  { key: "record", label: "记农事" },
  { key: "history", label: "历史记录" },
] as const;
const section = computed(
  () => tabs.find((tab) => tab.key === route.query.tab)?.key || "record",
);
const creating = computed(() => route.query.new === "1" || !farm.plots.length);
let version = 0;
function navigate(tab: string, plotId = farm.selectedId) {
  void router.push({
    path: "/fields",
    query: { ...(plotId != null ? { plot: String(plotId) } : {}), tab },
  });
}
function addField() {
  void router.push({ path: "/fields", query: { tab: "profile", new: "1" } });
}
function fieldSaved(id: number) {
  if (route.query.onboarding === "1") {
    void router.replace({ path: "/", query: { plot: String(id) } });
    return;
  }
  void router.replace({
    path: "/fields",
    query: { plot: String(id), tab: "profile" },
  });
}
function continueAdvice(id: string) {
  void router.push({ path: "/assistant", query: { run: id, fromRecord: "1" } });
}
watch(
  [() => route.fullPath, () => user.farmer?.farmerId, () => farm.loading],
  async () => {
    const current = ++version;
    if (route.path !== "/fields" || !user.farmer || farm.loading) return;
    error.value = "";
    const raw = route.query.plot;
    if (
      raw != null &&
      (typeof raw !== "string" ||
        !Number.isSafeInteger(Number(raw)) ||
        !farm.plots.some((p) => p.plotId === Number(raw)))
    ) {
      error.value = "找不到这块田，请从你的田块列表重新选择。";
      return;
    }
    const id = raw ? Number(raw) : (farm.selectedId ?? farm.plots[0]?.plotId);
    if (id != null && id !== farm.selectedId) await farm.select(id);
    if (current !== version) return;
    if (typeof route.query.run === "string") {
      try {
        const source = await runs.get(route.query.run);
        if (current !== version) return;
        const action = Number(route.query.action);
        if (
          source.plotId !== id ||
          !Number.isSafeInteger(action) ||
          action < 0 ||
          !source.plan?.actions[action]
        )
          throw new Error("这条建议与当前田块不匹配，请从原建议重新进入。");
        await nextTick();
        notebook.value?.openForAdvice(source, action);
      } catch (e) {
        if (current === version) error.value = (e as Error).message;
      }
    }
  },
  { immediate: true, flush: "post" },
);
onActivated(() => {
  if (route.path === "/fields" && user.farmer)
    void notebook.value?.refreshHistory();
});
</script>
<template>
  <div class="my-fields-page">
    <header class="fields-heading">
      <div>
        <h2>农事记录</h2>
      </div>
      <button v-if="user.farmer" class="button primary" @click="addField">
        ＋ 添加田块
      </button>
    </header>
    <section v-if="!user.farmer" class="fields-empty">
      <h3>先连接你自己的田。</h3>
      <p>登录后添加田块，记录实际农事，助手会在下次分析时读取。</p>
      <button class="button primary" @click="emit('login')">
        登录并管理我的田块
      </button>
    </section>
    <template v-else>
      <div v-if="!farm.plots.length" class="fields-empty">
        <h3>添加第一块田</h3>
        <p>填写名称、面积和作物，未知项可留空。</p>
      </div>
      <div class="fields-layout">
        <aside
          v-if="farm.plots.length"
          class="fields-list"
          aria-label="我的田块列表"
        >
          <h3>选择田块 <small>{{ farm.plots.length }}块</small></h3>
          <button
            v-for="plot in farm.plots"
            :key="plot.plotId"
            :aria-label="`选择田块：${plot.plotCode}`"
            :aria-pressed="!creating && farm.selectedId === plot.plotId"
            @click="navigate(section, plot.plotId)"
          >
            <b>{{ plot.plotCode }}</b
            ><span
              >{{
                plot.plotStatus === 1 ? farm.cropName(plot.cropId) : "休耕"
              }}
              · {{ plot.plotArea }}亩</span
            >
          </button>
        </aside>
        <section class="fields-content">
          <header class="field-current-heading"><div><span class="small-label">{{ creating ? '田块登记' : farm.selected?.plotStatus===1 ? '当前种植' : '当前休耕' }}</span><h3>
            {{
              creating ? "添加一块田" : farm.selected?.plotCode || "请选择田块"
            }}
          </h3><p v-if="!creating && farm.selected" class="field-current-meta"><Icon name="leaf" :size="16"/>{{ farm.selected.plotStatus===1 ? farm.cropName(farm.selected.cropId) : '待规划' }}<span>{{ farm.selected.plotArea }} 亩</span></p></div>
          <div v-if="!creating && farm.selected" class="field-current-actions"><router-link class="text-link" :to="{path:'/',query:{plot:String(farm.selectedId)}}">在农田中查看 ↗</router-link><router-link class="button secondary" :to="{path:'/assistant',query:{plot:String(farm.selectedId)}}">问助手 →</router-link></div></header>
          <nav v-if="!creating" class="fields-tabs" aria-label="田块功能">
            <button
              v-for="tab in tabs"
              :key="tab.key"
              :aria-pressed="section === tab.key"
              @click="navigate(tab.key)"
            >
              {{ tab.label }}
            </button>
          </nav>
          <p v-if="error" class="error-banner" role="alert">{{ error }}</p>
          <FarmerNotebook
            v-if="!error"
            ref="notebook"
            standalone
            :section="creating ? 'profile' : section"
            :create-new="creating"
            @field-saved="fieldSaved"
            @continue="continueAdvice"
          />
        </section>
      </div>
    </template>
  </div>
</template>
<style scoped>
.field-current-heading{display:flex;justify-content:space-between;align-items:center;gap:20px;padding-bottom:22px;border-bottom:1px solid var(--line);margin-bottom:20px;min-width:0}.field-current-heading>div{min-width:0}.field-current-heading h3{margin:8px 0;font-size:23px;overflow-wrap:anywhere}.field-current-meta{display:flex;align-items:center;gap:8px;margin:0;font-size:13px;color:#536a5e}.field-current-meta>span{margin-left:8px;padding-left:14px;border-left:1px solid var(--line);color:var(--muted)}.field-current-actions{display:flex;align-items:center;gap:16px;flex-wrap:wrap;font-size:12px;flex-shrink:0}
@media(max-width:760px){.field-current-heading{align-items:flex-start;flex-direction:column;gap:12px}.field-current-heading h3{font-size:21px}.field-current-actions{width:100%;justify-content:space-between}}
.my-fields-page {
  max-width: 1200px;
  margin: auto;
}
.fields-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  margin: 12px 0 28px;
}
.fields-heading h2 {
  font: clamp(30px, 4vw, 44px) var(--serif);
  margin: 10px 0;
  color: #294e42;
}
.fields-heading p,
.fields-empty p {
  color: #6b7c70;
  line-height: 1.8;
}
.fields-layout {
  display: grid;
  grid-template-columns: 230px minmax(0, 1fr);
  gap: 24px;
}
.fields-layout:not(:has(.fields-list)) {
  grid-template-columns: 1fr;
}
.fields-list {
  padding: 18px;
  border: 1px solid #dce5d7;
  border-radius: 16px;
  background: #f1f5eb;
  align-self: start;
}
.fields-list h3 {
  font-size: 15px;
  margin: 0 0 14px;
}
.fields-list small {
  color: #72806c;
}
.fields-list button {
  display: grid;
  gap: 7px;
  text-align: left;
  width: 100%;
  padding: 14px;
  margin: 8px 0;
  border: 1px solid transparent;
  background: transparent;
  border-radius: 12px;
  overflow-wrap: anywhere;
  cursor: pointer;
}
.fields-list button[aria-pressed="true"] {
  background: #fffdf5;
  border-color: #a4b98c;
  box-shadow: 0 3px 10px #334c2e0a;
}
.fields-list span {
  font-size: 12px;
  color: #72806c;
}
.fields-content {
  min-width: 0;
}
.fields-content > h3 {
  font-size: 22px;
  margin: 0 0 16px;
  overflow-wrap: anywhere;
}
.fields-tabs {
  display: flex;
  gap: 8px;
  padding: 5px;
  background: #edf0e7;
  border-radius: 12px;
  margin-bottom: 18px;
}
.fields-tabs button {
  flex: 1;
  border: 0;
  background: transparent;
  border-radius: 9px;
  padding: 12px;
  color: #5a6f60;
  cursor: pointer;
  font: inherit;
}
.fields-tabs button[aria-pressed="true"] {
  background: #fffdf5;
  color: #294e42;
  font-weight: 600;
  box-shadow: 0 2px 7px #203e2c0d;
}
.fields-ask {
  display: block;
  margin: 20px 0;
  color: #3c6851;
}
.fields-empty {
  padding: 24px;
  border: 1px solid #e0e6d7;
  background: #fffdf5;
  border-radius: 16px;
  margin-bottom: 22px;
}
@media (max-width: 760px) {
  .fields-heading {
    align-items: flex-start;
    flex-wrap: wrap;
    gap: 12px;
  }
  .fields-heading .button {
    width: 100%;
  }
  .fields-layout {
    grid-template-columns: 1fr;
    gap: 18px;
  }
  .fields-list {
    display: flex;
    gap: 8px;
    overflow-x: auto;
    padding: 12px;
  }
  .fields-list h3 {
    display: none;
  }
  .fields-list button {
    min-width: 150px;
    width: auto;
    flex-shrink: 0;
    margin: 0;
  }
  .fields-tabs {
    position: sticky;
    top: 0;
    z-index: 3;
  }
  .fields-tabs button {
    padding: 12px 8px;
  }
  .my-fields-page {
    min-width: 0;
  }
}
</style>
