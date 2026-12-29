<template>
  <svg viewBox="0 0 740 322" aria-hidden="true" fill="none" xmlns="http://www.w3.org/2000/svg" class="campus">
    <defs>
      <pattern id="windows" width="28" height="42" patternUnits="userSpaceOnUse">
        <path d="M6 5h14v22H6zM13 5v22M6 13h14" stroke="currentColor" opacity=".68" fill="#183e4b" />
      </pattern>
      <g id="tree" stroke="currentColor" fill="#153d49">
        <path d="M0 0c-52 0-20-101 0-115C18-105 51 0 0 0z" />
        <path d="M0-78v98M-14-46 0-32l13-14M-18-29 0-13l17-14" />
      </g>
      <g id="tower" stroke="currentColor" fill="#173d4c">
        <path d="M0 0h164v109H0z" fill="url(#windows)" />
        <path d="M-4 0h172v-8H-4zM12-9v-8h140v8M0 106h165v5H0z" />
      </g>
    </defs>
    <circle cx="524" cy="111" r="76" fill="#b4dfc4" opacity=".15" />
    <g stroke="currentColor" stroke-width="1.3" stroke-linejoin="round">
      <path d="M0 205Q64 153 163 190T346 182T500 163Q634 97 740 160V310H0" fill="#234c54" opacity=".54" />
      <path
        d="M0 176Q180 95 323 184T641 191Q693 156 740 183M51 118h122m-36-9h136m200-42h100m-54-10h124m-58 51h143M0 139h87"
        opacity=".4"
      />
      <path d="M262 68q8-2 17 7 6-10 17-12m-89 29q7-4 12 4 5-10 13-9m339 21q6-4 12 4 4-8 12-9" />
      <use href="#tower" x="107" y="165" />
      <use href="#tower" x="470" y="165" />
      <path
        d="M270 155h200v117H270zM342 135V75h56v60M335 75h70v-6h-70zM338 69l32-37 32 37zM370 33V6M370 8l31 6-31 7"
        fill="#163744"
      />
      <circle cx="370" cy="100" r="16" />
      <path d="M370 88v12l10 5" />
      <path
        d="M247 160l123-46 123 46zM247 160h246v9H247zm23-7 100-32 100 32zM310 274v-75a17 17 0 0 1 34 0v75M396 274v-75a17 17 0 0 1 34 0v75M353 274v-75a17 17 0 0 1 34 0v75M370 182v90M354 211h32"
      />
      <g v-for="x in [269, 298, 439, 467]" :key="x"><path :d="'M' + x + ' 169h9v101h-9z'" /></g>
      <path d="M257 272h229v7H257zM249 279h245v7H249zM240 286h262v6H240zM0 292h740M122 303h494M175 312h390" />
      <use href="#tree" x="84" y="258" />
      <use href="#tree" x="40" y="271" />
      <use href="#tree" x="641" y="262" />
      <use href="#tree" x="696" y="270" />
      <use href="#tree" x="220" y="270" />
      <use href="#tree" x="521" y="272" />
    </g>
  </svg>
</template>
