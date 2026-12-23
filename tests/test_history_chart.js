const fs = require("fs"), vm = require("vm"), assert = require("assert");
const script = fs.readFileSync("frontend/public/js/history.js", "utf8");
function run(points) {
  const calls=[];
  const ctx = new Proxy({}, {get(o,k){return (...args)=>calls.push([k,...args]);},set(o,k,v){o[k]=v;return true;}});
  const canvas={clientWidth:800,clientHeight:270,width:0,height:0,getContext:()=>ctx,
    dataset:{chart:JSON.stringify({points,series:[{key:"cpuPercent",color:"#2dd4bf"}],unit:"%",max:100,period:"1h"})},parentElement:{}};
  vm.runInNewContext(script,{document:{querySelectorAll:()=>[canvas]},window:{devicePixelRatio:1},ResizeObserver:class{observe(){}},requestAnimationFrame:f=>f(),Intl,Math,Number,Date,JSON});
  return calls;
}
const empty=run([{timestamp:1000,cpuPercent:null}]);
assert(empty.some(c=>c[0]==="fillText"&&c[1]==="Aguardando amostras reais"));
const gap=run([{timestamp:1000,cpuPercent:20},{timestamp:1060,cpuPercent:null},{timestamp:1120,cpuPercent:60}]);
assert.equal(gap.filter(c=>c[0]==="arc").length,2);
assert.equal(gap.filter(c=>c[0]==="lineTo").length,5); // apenas a grade; nenhum segmento liga as duas amostras
const adjacent=run([{timestamp:1000,cpuPercent:20},{timestamp:1060,cpuPercent:60}]);
assert.equal(adjacent.filter(c=>c[0]==="lineTo").length,6);
console.log("3 testes de gráfico OK: vazio, lacuna e linha contínua.");
