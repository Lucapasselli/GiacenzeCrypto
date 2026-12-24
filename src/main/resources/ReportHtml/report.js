(function(){
"use strict";
var DATI=JSON.parse(document.getElementById("dati").textContent);
var PAGINA=100;
var inStampa=false;
var ridisegni=[];
function dimensione(){return inStampa?1000000000:PAGINA;}
function el(tag,cls,testo){var e=document.createElement(tag);if(cls)e.className=cls;if(testo!==undefined)e.textContent=testo;return e;}
function numero(s){if(s===null||s===undefined||s==="")return null;var n=parseFloat(String(s).replace(/\./g,"").replace(",","."));return isNaN(n)?null:n;}
/* Le date arrivano come 23/12/2026: per ordinarle e per chi le cerca come 2026-12-23 si leggono dall'anno */
function chiave(s){return s.replace(/^(\d\d)\/(\d\d)\/(\d{4})/,"$3-$2-$1");}
function euro(c){return (c/100).toLocaleString("it-IT",{minimumFractionDigits:2,maximumFractionDigits:2});}
function costruisci(t,radice){
  var righe=t.righe,col=t.colonne,dett=t.dettagli||{};
  var idx=[];for(var i=0;i<righe.length;i++)idx.push(i);
  var stato={cerca:"",filtri:{},ord:-1,verso:1,pagina:0,aperti:{}};
  var barra=el("div","barra");
  var cerca=el("input");cerca.type="search";cerca.placeholder="Cerca";cerca.setAttribute("aria-label","Cerca");
  barra.appendChild(cerca);
  var selezioni=[];
  col.forEach(function(c,ci){
    if(!c.f)return;
    var vals={};righe.forEach(function(r){vals[r[ci]]=1;});
    var v=Object.keys(vals).sort();
    if(v.length<2||v.length>80)return;
    var s=el("select");s.setAttribute("aria-label",c.t);
    var o=el("option","","Tutti: "+c.t);o.value="";s.appendChild(o);
    v.forEach(function(x){var p=el("option","",x===""?"(vuoto)":x);p.value=x;s.appendChild(p);});
    s.addEventListener("change",function(){if(s.value==="")delete stato.filtri[ci];else stato.filtri[ci]=s.value;stato.pagina=0;disegna();});
    selezioni.push(s);barra.appendChild(s);
  });
  var azzera=el("button","","Azzera");barra.appendChild(azzera);
  var conteggio=el("span","conteggio");barra.appendChild(conteggio);
  var scorri=el("div","scorri");var tab=el("table");scorri.appendChild(tab);
  var pagine=el("div","pagine");
  if(righe.length>10)radice.appendChild(barra);
  radice.appendChild(scorri);radice.appendChild(pagine);
  cerca.addEventListener("input",function(){stato.cerca=cerca.value.toLowerCase();stato.pagina=0;disegna();});
  azzera.addEventListener("click",function(){cerca.value="";stato.cerca="";stato.filtri={};selezioni.forEach(function(s){s.value="";});stato.pagina=0;disegna();});
  function visibili(){
    var out=[];
    for(var k=0;k<righe.length;k++){
      var r=righe[k],ok=true;
      for(var f in stato.filtri){if(r[f]!==stato.filtri[f]){ok=false;break;}}
      if(ok&&stato.cerca){
        var tro=false;
        for(var j=0;j<r.length;j++){if(r[j].toLowerCase().indexOf(stato.cerca)>=0||chiave(r[j]).indexOf(stato.cerca)>=0){tro=true;break;}}
        ok=tro;
      }
      if(ok)out.push(k);
    }
    if(stato.ord>=0){
      var c=stato.ord,num=col[c].n,vs=stato.verso;
      out.sort(function(a,b){
        var x=righe[a][c],y=righe[b][c],r;
        if(num){var nx=numero(x),ny=numero(y);
          if(nx===null&&ny===null)r=0;else if(nx===null)return 1;else if(ny===null)return -1;else r=nx-ny;}
        else{x=chiave(x);y=chiave(y);r=x<y?-1:x>y?1:0;}
        return r===0?a-b:r*vs;
      });
    }
    return out;
  }
  function disegna(){
    var vis=visibili();
    var pagineTot=Math.max(1,Math.ceil(vis.length/dimensione()));
    if(stato.pagina>=pagineTot)stato.pagina=pagineTot-1;
    conteggio.textContent=vis.length+" di "+righe.length+" righe";
    tab.textContent="";
    var testa=el("thead"),tr=el("tr");
    if(Object.keys(dett).length>0)tr.appendChild(el("th"));
    col.forEach(function(c,ci){
      var th=el("th","ord"+(c.n?" num":""),c.t);
      if(stato.ord===ci)th.className+=stato.verso>0?" asc":" disc";
      th.addEventListener("click",function(){
        if(stato.ord===ci){if(stato.verso>0)stato.verso=-1;else{stato.ord=-1;stato.verso=1;}}else{stato.ord=ci;stato.verso=1;}
        disegna();
      });
      tr.appendChild(th);
    });
    testa.appendChild(tr);tab.appendChild(testa);
    var corpo=el("tbody"),da=inStampa?0:stato.pagina*dimensione(),a=Math.min(vis.length,da+dimensione());
    var conDett=Object.keys(dett).length>0;
    for(var p=da;p<a;p++){
      var k=vis[p],r=righe[k],riga=el("tr");
      if(conDett){
        var td0=el("td");
        if(dett[k]){
          var b=el("button","apri",stato.aperti[k]?"-":"+");b.setAttribute("aria-label","Dettaglio");
          (function(kk){b.addEventListener("click",function(){stato.aperti[kk]=!stato.aperti[kk];disegna();});})(k);
          td0.appendChild(b);
        }
        riga.appendChild(td0);
      }
      r.forEach(function(v,ci){
        var td=el("td",col[ci].n?"num":(v.length>48?"lungo":""),v);
        if(col[ci].s){var n=numero(v);if(n!==null&&n>0)td.className+=" pos";else if(n!==null&&n<0)td.className+=" neg";}
        riga.appendChild(td);
      });
      corpo.appendChild(riga);
      if(dett[k]&&stato.aperti[k]){
        var rd=el("tr","dettaglio"),tdd=el("td");tdd.colSpan=col.length+1;
        var st=el("table"),sh=el("thead"),sr=el("tr");
        (t.colonneDettaglio||[]).forEach(function(h){sr.appendChild(el("th","",h));});
        sh.appendChild(sr);st.appendChild(sh);
        var sb=el("tbody");
        dett[k].forEach(function(d){var x=el("tr");d.forEach(function(v){x.appendChild(el("td","",v));});sb.appendChild(x);});
        st.appendChild(sb);var cd=el("div","dett");cd.appendChild(st);tdd.appendChild(cd);rd.appendChild(tdd);corpo.appendChild(rd);
      }
    }
    tab.appendChild(corpo);
    var somme=[],haSomma=false;
    col.forEach(function(c,ci){
      if(!c.s){somme.push(null);return;}
      haSomma=true;var tot=0;
      vis.forEach(function(k){var n=numero(righe[k][ci]);if(n!==null)tot+=Math.round(n*100);});
      somme.push(tot);
    });
    if(haSomma&&vis.length>0){
      var pie=el("tfoot"),fr=el("tr");
      if(conDett)fr.appendChild(el("td"));
      var primo=true;
      col.forEach(function(c,ci){
        var td=el("td",c.n?"num":"");
        if(somme[ci]!==null)td.textContent=euro(somme[ci]);else if(primo){td.textContent="Totale righe visibili";primo=false;}
        fr.appendChild(td);
      });
      pie.appendChild(fr);tab.appendChild(pie);
    }
    pagine.textContent="";
    if(pagineTot>1){
      var prec=el("button","","Precedente"),succ=el("button","","Successiva");
      prec.disabled=stato.pagina===0;succ.disabled=stato.pagina>=pagineTot-1;
      prec.addEventListener("click",function(){stato.pagina--;disegna();});
      succ.addEventListener("click",function(){stato.pagina++;disegna();});
      pagine.appendChild(prec);pagine.appendChild(el("span","conteggio","Pagina "+(stato.pagina+1)+" di "+pagineTot));pagine.appendChild(succ);
    }
  }
  ridisegni.push(disegna);
  disegna();
}
var cont=document.querySelectorAll(".tabella");
for(var i=0;i<cont.length;i++){var t=DATI[parseInt(cont[i].getAttribute("data-indice"),10)];if(t)costruisci(t,cont[i]);}
function tutte(){for(var i=0;i<ridisegni.length;i++)ridisegni[i]();}
window.addEventListener("beforeprint",function(){var d=document.querySelectorAll("details");for(var i=0;i<d.length;i++)d[i].open=true;inStampa=true;tutte();});
window.addEventListener("afterprint",function(){inStampa=false;tutte();});
})();
