// Independent product illustrations for the local sample catalogue, served by Spring Boot.
const fs=require('node:fs'),path=require('node:path')
const dir=path.join(__dirname,'backend/src/main/resources/static/catalog');fs.mkdirSync(dir,{recursive:true})
const r=(x,y,w,h,a,f)=>`<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${a}" fill="${f}"/>`
const c=(x,y,r,f)=>`<circle cx="${x}" cy="${y}" r="${r}" fill="${f}"/>`
const line=(d,f,w)=>`<path d="${d}" stroke="${f}" stroke-width="${w}" stroke-linecap="round" fill="none"/>`
const m='url(#metal)',d='#202832',b='url(#body)',s='url(#screen)',g='url(#shade)'
const lens=(x,y,R)=>c(x,y,R,m)+c(x,y,R*.9,d)+c(x,y,R*.74,g)+c(x+1,y-1,R*.6,'#0e1828')+c(x-R*.18,y-R*.26,R*.17,'#6a8eaf')
const items={
 phone: r(200,70,202,385,32,b)+r(214,83,108,108,23,m)+lens(243,111,26)+lens(243,162,26)+lens(293,139,26)+c(295,101,9,'#faf5dc')+'<g transform="rotate(12 450 278)">'+r(371,80,202,384,33,m)+r(375,84,194,376,31,d)+r(381,90,182,364,28,s)+r(442,99,60,15,9,'#142025')+r(434,439,72,4,2,'white')+'</g>',
 camera:r(147,155,424,253,33,d)+r(183,126,71,34,6,g)+r(458,126,58,32,4,d)+`<path d="M150 226V171Q150 151 170 151H280L311 104H417L457 151H547Q568 151 568 172V226Z" fill="${m}"/>`+r(160,206,77,171,23,g)+r(476,166,61,24,5,'#e6ecec')+c(362,277,141,d)+lens(362,277,128)+c(364,277,87,'#101d26')+lens(364,277,71),
 headset:line('M207 316V232a153 153 0 0 1 306 0v84',g,38)+line('M207 303V232a153 153 0 0 1 306 0v71',b,33)+line('M219 264V235a141 141 0 0 1 282 0v29',m,8)+[0,1].map(i=>`<g transform="translate(${i?720:0} 0) scale(${i?-1:1} 1) rotate(-16 242 340)">`+r(197,238,126,201,60,g)+r(189,239,115,195,54,b)+r(165,260,93,154,45,m)+r(161,269,87,134,42,b)+c(203,385,4,'white')+'</g>').join(''),
 computer:r(104,100,512,329,19,g)+r(108,96,504,330,17,d)+r(121,109,478,299,7,s)+`<path d="M70 421H650L613 451H108Z" fill="${m}"/>`+r(62,418,596,10,5,'#ecf0f0')+r(309,419,102,8,4,'#6f8086')+c(360,103,3,'#748991'),
 watch:r(267,15,186,510,45,b)+r(205,98,315,342,76,g)+r(510,180,26,62,10,d)+r(202,90,315,342,76,m)+r(214,102,291,318,68,'#131d27')+[112,91,70].map((a,i)=>`<circle cx="360" cy="260" r="${a}" fill="none" stroke="${['#f28865','#a1edc2','#6cbad8'][i]}" stroke-width="15" stroke-dasharray="${a*(5.7-i*.9)} 999" transform="rotate(-90 360 260)"/>`).join('')+line('M331 226L360 260L403 235','white',8)+c(360,260,8,'#ffbc55'),
 keyboard:r(54,140,612,266,20,g)+r(54,129,612,265,20,b)+Array.from({length:5},(_,j)=>Array.from({length:12},(_,i)=>{if(j===4&&i>2&&i<9)return '';const x=72+i*48,y=144+j*47,w=j===4&&i===2?331:42;return r(x,y,w,42,6,g)+r(x,y-3,w,38,6,i===0&&j===0||i===11&&j===2?'#f59453':i>9||j===4?m:'#f4f2e9')+r(x+8,y+6,8,3,1,'#647575')}).join('')).join(''),
 reader:r(198,54,324,439,22,g)+r(194,48,324,439,22,b)+r(213,69,285,372,6,'#f8f5e8')+r(231,97,147,9,3,d)+r(231,118,100,6,3,g)+`<path d="M232 249L292 157L344 221L392 182L478 249Z" fill="${b}"/>`+c(435,160,15,'#f2b45e')+Array.from({length:8},(_,i)=>r(232,275+i*18,i%3===0?179:244,5,2,'#99a3a2')).join('')+c(356,462,8,m),
 speaker:r(142,119,436,320,44,g)+r(139,105,436,320,44,b)+r(158,124,398,282,32,g)+[0,1].map(i=>c(258+i*197,270,87,d)+c(258+i*197,266,60,g)+c(258+i*197,263,38,b)).join('')+r(297,146,125,17,7,m)+c(269,153,5,'#ffd690'),
 tablet:r(109,85,508,383,24,g)+r(105,76,508,383,24,m)+r(110,81,498,373,21,d)+r(124,95,470,344,14,s)+r(209,51,318,15,8,'#fffffe')+`<path d="M209 51L186 59L209 66Z" fill="${m}"/>`,
 console:r(77,145,566,265,56,g)+r(77,132,566,265,56,b)+r(165,132,389,265,5,d)+r(183,154,353,221,8,s)+lens(121,206,27)+lens(597,304,27)+r(94,299,54,16,3,d)+r(113,280,16,54,3,d)+[[597,191],[620,214],[574,214],[597,237]].map(([x,y])=>c(x,y,9,d)).join('')
}
const palette=[['#c6e4de','#418880','#144A50','#ffa85b'],['#efe1ce','#56605d','#252831','#7d9a9d'],['#e4e3ed','#b5b6d4','#555a82','#9b87d9'],['#d5e4ee','#647d94','#263a55','#7dc9d1'],['#e6e8d0','#959f69','#474b2b','#ffa34a'],['#f1ded5','#dca482','#8c4533','#d09561']]
const grad=(id,a,b,c)=>`<linearGradient id="${id}" x2="1" y2="1"><stop stop-color="${a}"/><stop offset=".45" stop-color="${b}"/><stop offset="1" stop-color="${c}"/></linearGradient>`
for(const [j,[name,shape]] of Object.entries(items).entries()) for(const v of [1,2]){
 const i=j+v-1,[bg,mid,deep,accent]=palette[i%palette.length]
 const svg=`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 720 540"><defs>${grad('bg',bg,bg,'#fafaf8')}${grad('metal','#eef0ea','#b8c1c4','#647077')}${grad('body','#f1f3ef',mid,deep)}${grad('shade',mid,deep,'#121c20')}${grad('screen',deep,mid,accent)}<filter id="blur" x="-60%" width="240%" y="-200%" height="500%"><feGaussianBlur stdDeviation="20"/></filter></defs><rect width="720" height="540" fill="url(#bg)"/><circle cx="${i%2?100:610}" cy="20" r="310" fill="white" opacity=".18"/><ellipse cx="370" cy="444" rx="211" ry="26" filter="url(#blur)" opacity=".23" fill="${deep}"/><g transform="translate(360 270) rotate(${i%2?8:-9}) scale(${name==='watch' ? .81 : .91}) translate(-360 -270)">${shape}</g></svg>`
 fs.writeFileSync(path.join(dir,`${name}-${v}.svg`),svg)
}
