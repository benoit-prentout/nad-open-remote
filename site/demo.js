(d=>{
const $=s=>d.querySelector(s),all=s=>[...d.querySelectorAll(s)],amp=$('.amp'),k=$('#k'),MIN=-80,MAX=-20
const D=['abcdef','bc','abdeg','abcdg','bcfg','acdfg','acdefg','abc','abcdefg','abcdfg']
let v=-27,last=null
const on=(s,x)=>$(s).setAttribute('aria-pressed',x),is=s=>$(s).getAttribute('aria-pressed')=='true'
const lit=(s,x)=>$(s).classList.toggle('on',x)
function show(){
const db=Math.round(v),m=is('#m'),n=Math.abs(db)*10,s=m?['','g','g','g']:[db<0?'g':'',n>99?D[n/100|0]:'',D[(n/10|0)%10]+'.',D[0]]
all('.glass g g').forEach((g,i)=>[...g.children].forEach(p=>p.classList.toggle('l',s[i].includes(p.dataset.s))))
lit('#tb',is('#e'));lit('#tm',m);lit('#tl',db>=MAX);amp.classList.toggle('off',!is('#p'))
k.setAttribute('aria-valuenow',db);k.setAttribute('aria-valuetext',db+' dB')
}
function move(x){if(is('#p')){v=Math.min(MAX,Math.max(MIN,x));show()}}
const angle=e=>{const r=k.getBoundingClientRect();return Math.atan2(e.clientY-r.top-r.height/2,e.clientX-r.left-r.width/2)*180/Math.PI}
k.onpointerdown=e=>{last=angle(e);k.setPointerCapture(e.pointerId)}
k.onpointermove=e=>{if(last===null)return;const a=angle(e);let t=a-last;if(t>180)t-=360;if(t<-180)t+=360;last=a;move(v+t/9)}
k.onpointerup=k.onpointercancel=()=>{last=null}
k.onkeydown=e=>{const s={ArrowUp:1,ArrowRight:1,ArrowDown:-1,ArrowLeft:-1,PageUp:5,PageDown:-5}[e.key];if(s){e.preventDefault();move(v+s)}}
all('#p,#e,#m').forEach(b=>b.onclick=()=>{if(b.id=='p'||is('#p')){on('#'+b.id,!is('#'+b.id));show()}})
$('#dn').onclick=()=>move(Math.round(v)-1)
$('#up').onclick=()=>move(Math.round(v)+1)
all('.src button').forEach(b=>b.onclick=()=>{if(is('#p'))all('.src button').forEach(o=>{o.classList.toggle('on',o==b);o.setAttribute('aria-pressed',o==b)})})
})(document)
