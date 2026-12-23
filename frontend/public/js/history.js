/* Gráficos locais: sem CDN, sem envio de telemetria e sem extrapolar lacunas. */
(() => {
  "use strict";
  const finite = x => typeof x === "number" && Number.isFinite(x);
  const color = (s, fallback) => /^#[0-9a-f]{6}$/i.test(s || "") ? s : fallback;
  function render(canvas, config) {
    const ctx = canvas.getContext("2d");
    if (!ctx) return;
    const width = Math.max(200, canvas.clientWidth);
    const height = Math.max(160, canvas.clientHeight);
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const w = Math.round(width * dpr), h = Math.round(height * dpr);
    if (canvas.width !== w || canvas.height !== h) {canvas.width=w;canvas.height=h;}
    ctx.setTransform(dpr,0,0,dpr,0,0);
    ctx.clearRect(0,0,width,height);
    const pts = Array.isArray(config.points) ? config.points : [];
    const series = Array.isArray(config.series) ? config.series : [];
    ctx.font = "11px system-ui, sans-serif";
    ctx.fillStyle = "#90a3b7";
    if (!pts.length || !pts.some(p=>series.some(s=>finite(p[s.key])))) {
      ctx.textAlign="center";ctx.fillText("Aguardando amostras reais",width/2,height/2);return;
    }
    const maxValue=Math.max(config.max||100,...pts.flatMap(p=>series.map(s=>finite(p[s.key])?p[s.key]:0)));
    const ymax=Math.ceil(maxValue/25)*25;
    const l=48,r=14,t=14,b=35,plotW=Math.max(1,width-l-r),plotH=Math.max(1,height-t-b);
    const x = i => l+(pts.length===1?0.5:i/(pts.length-1))*plotW;
    const y = v => t+plotH*(1-Math.max(0,Math.min(ymax,v))/ymax);
    ctx.lineWidth=1;ctx.strokeStyle="#273546";ctx.fillStyle="#90a3b7";ctx.textAlign="right";
    for(let i=0;i<=4;i++) {
      const value=ymax*i/4, py=y(value);
      ctx.beginPath();ctx.moveTo(l,py);ctx.lineTo(width-r,py);ctx.stroke();
      ctx.fillText(Math.round(value)+(config.unit==="°C"?"°":"%"),l-7,py+4);
    }
    const days=config.period==="7d"||config.period==="30d";
    const fmt=new Intl.DateTimeFormat("pt-BR",days?{timeZone:"America/Porto_Velho",day:"2-digit",month:"2-digit"}:{timeZone:"America/Porto_Velho",hour:"2-digit",minute:"2-digit",hourCycle:"h23"});
    const count=Math.min(pts.length,width<450?3:5);
    ctx.textAlign="center";
    for(let i=0;i<count;i++){
      const j=count===1?0:Math.round(i*(pts.length-1)/(count-1));
      ctx.fillText(fmt.format(new Date(pts[j].timestamp*1000)),x(j),height-10);
    }
    for (const s of series) {
      ctx.strokeStyle=color(s.color,"#2dd4bf");ctx.fillStyle=ctx.strokeStyle;ctx.lineWidth=2;ctx.lineJoin="round";
      let active=false;ctx.beginPath();
      for(let i=0;i<pts.length;i++){
        const v=pts[i][s.key];
        if(!finite(v)){active=false;continue;}
        if(active)ctx.lineTo(x(i),y(v));else ctx.moveTo(x(i),y(v));
        active=true;
      }
      ctx.stroke();
      for(let i=0;i<pts.length;i++){
        const v=pts[i][s.key];
        if(!finite(v))continue;
        const isolated=(i===0||!finite(pts[i-1][s.key]))&&(i===pts.length-1||!finite(pts[i+1][s.key]));
        if(pts.length<=40||isolated){ctx.beginPath();ctx.arc(x(i),y(v),2.4,0,Math.PI*2);ctx.fill();}
      }
    }
  }
  const charts=[];
  for(const canvas of document.querySelectorAll("canvas.metric-chart")){
    try{charts.push({canvas,config:JSON.parse(canvas.dataset.chart)});}catch(_){}
  }
  let pending=false;
  function redraw(){
    if(pending)return;pending=true;
    requestAnimationFrame(()=>{pending=false;for(const c of charts)render(c.canvas,c.config);});
  }
  if(typeof ResizeObserver!=="undefined"){
    const observer=new ResizeObserver(redraw);
    for(const c of charts)observer.observe(c.canvas.parentElement);
  }else window.addEventListener("resize",redraw);
  redraw();
})();
