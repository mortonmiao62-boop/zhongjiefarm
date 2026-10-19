<script setup lang="ts">
import { useFarmStore } from "../stores/farm";
const farm = useFarmStore();
const shapes = [
  "95,110 300,64 365,183 157,238",
  "326,58 550,22 599,135 393,181",
  "174,263 380,204 448,330 252,398",
  "415,201 620,155 698,280 481,328",
  "283,423 474,352 540,461 349,534",
];
const labels = [
  { x: 228, y: 150 },
  { x: 461, y: 103 },
  { x: 310, y: 299 },
  { x: 548, y: 244 },
  { x: 406, y: 431 },
];
</script>
<template>
  <div class="field-map">
    <div class="map-caption">
      <span class="mini-dot"></span> 田块示意 <span>非实际地理边界</span>
    </div>
    <svg
      viewBox="0 0 760 520"
      role="group"
      aria-label="交互田块示意图"
      class="field-svg"
    >
      <defs>
        <pattern
          id="field-rows"
          width="13"
          height="13"
          patternUnits="userSpaceOnUse"
          patternTransform="rotate(-24)"
        >
          <path d="M0 0v13" stroke="#f6f4dd" stroke-width="2" opacity=".28" />
        </pattern>
        <pattern
          id="field-dots"
          width="22"
          height="22"
          patternUnits="userSpaceOnUse"
        >
          <circle cx="10" cy="10" r="2" fill="#f6f4dd" opacity=".3" />
        </pattern>
        <filter id="field-shadow">
          <feDropShadow
            dx="0"
            dy="8"
            stdDeviation="8"
            flood-color="#243d26"
            flood-opacity=".12"
          />
        </filter>
      </defs>
      <path
        d="M-25 425C125 390 88 320 193 309S362 277 447 244 620 310 810 147"
        fill="none"
        stroke="#c4d2cd"
        stroke-width="28"
      />
      <path
        d="M-25 425C125 390 88 320 193 309S362 277 447 244 620 310 810 147"
        fill="none"
        stroke="#e4ece5"
        stroke-width="2"
        stroke-dasharray="10 9"
      />
      <path
        d="m76 83 265 453M316 29l259 485M57 263l613-144M195 440l540-158"
        stroke="#d8d6bd"
        stroke-width="11"
        fill="none"
      />
      <path
        d="m76 83 265 453M316 29l259 485M57 263l613-144M195 440l540-158"
        stroke="#f1eee0"
        stroke-width="7"
        fill="none"
      />
      <g
        v-for="(plot, i) in farm.plots.slice(0, 5)"
        :key="plot.plotId"
        class="map-plot"
        :class="{ selected: farm.selectedId === plot.plotId }"
        role="button"
        tabindex="0"
        :aria-label="'选择' + plot.plotCode"
        :aria-pressed="farm.selectedId === plot.plotId"
        @click="farm.select(plot.plotId)"
        @keydown.enter="farm.select(plot.plotId)"
        @keydown.space.prevent="farm.select(plot.plotId)"
      >
        <polygon
          :points="shapes[i]"
          :fill="['#708567', '#b7b478', '#8d9a65', '#70876f', '#b3a979'][i]"
          filter="url(#field-shadow)"
        />
        <polygon
          :points="shapes[i]"
          :fill="i === 0 ? 'url(#field-dots)' : 'url(#field-rows)'"
        />
        <polygon
          class="plot-outline"
          :points="shapes[i]"
          fill="none"
          stroke="#f8f7e8"
          stroke-width="3"
        />
        <g :transform="`translate(${labels[i].x}, ${labels[i].y})`">
          <rect x="-51" y="-17" width="102" height="35" rx="5" fill="#fcfbf1" />
          <text
            text-anchor="middle"
            y="6"
            fill="#283b2f"
            font-size="15"
            font-family="sans-serif"
          >
            {{ String(i + 1).padStart(2, "0") }} ·
            {{ farm.cropName(plot.cropId) }}
          </text>
        </g>
      </g>
      <g fill="#5b7357" opacity=".8">
        <circle cx="88" cy="300" r="15" />
        <circle cx="66" cy="320" r="11" />
        <circle cx="668" cy="89" r="18" />
        <circle cx="692" cy="116" r="12" />
        <circle cx="630" cy="416" r="19" />
        <circle cx="655" cy="435" r="13" />
      </g>
      <g transform="translate(68,450)" stroke="#526254" fill="none">
        <path d="M0 20V-20m-8 10 8-10 8 10" />
        <text
          x="0"
          y="-30"
          stroke="none"
          fill="#526254"
          text-anchor="middle"
          font-size="12"
        >
          N
        </text>
      </g>
    </svg>
    <div class="map-bottom">
      <span>点击田块，查看生长状况</span
      ><span class="map-scale">━━━━ &nbsp; 示意图</span>
    </div>
  </div>
</template>
