var ke=Object.defineProperty;var Pe=Object.getOwnPropertyDescriptor;var u=(i,e,t,s)=>{for(var r=s>1?void 0:s?Pe(e,t):e,o=i.length-1,n;o>=0;o--)(n=i[o])&&(r=(s?n(e,t,r):n(r))||r);return s&&r&&ke(e,t,r),r};var B=globalThis,F=B.ShadowRoot&&(B.ShadyCSS===void 0||B.ShadyCSS.nativeShadow)&&"adoptedStyleSheets"in Document.prototype&&"replace"in CSSStyleSheet.prototype,W=Symbol(),pe=new WeakMap,G=class{constructor(e,t,s){if(this._$cssResult$=!0,s!==W)throw Error("CSSResult is not constructable. Use `unsafeCSS` or `css` instead.");this.cssText=e,this.t=t}get styleSheet(){let e=this.o,t=this.t;if(F&&e===void 0){let s=t!==void 0&&t.length===1;s&&(e=pe.get(t)),e===void 0&&((this.o=e=new CSSStyleSheet).replaceSync(this.cssText),s&&pe.set(t,e))}return e}toString(){return this.cssText}},ue=i=>new G(typeof i=="string"?i:i+"",void 0,W),y=(i,...e)=>{let t=i.length===1?i[0]:e.reduce((s,r,o)=>s+(n=>{if(n._$cssResult$===!0)return n.cssText;if(typeof n=="number")return n;throw Error("Value passed to 'css' function must be a 'css' function result: "+n+". Use 'unsafeCSS' to pass non-literal values, but take care to ensure page security.")})(r)+i[o+1],i[0]);return new G(t,i,W)},he=(i,e)=>{if(F)i.adoptedStyleSheets=e.map(t=>t instanceof CSSStyleSheet?t:t.styleSheet);else for(let t of e){let s=document.createElement("style"),r=B.litNonce;r!==void 0&&s.setAttribute("nonce",r),s.textContent=t.cssText,i.appendChild(s)}},Z=F?i=>i:i=>i instanceof CSSStyleSheet?(e=>{let t="";for(let s of e.cssRules)t+=s.cssText;return ue(t)})(i):i;var{is:Re,defineProperty:Ie,getOwnPropertyDescriptor:Ne,getOwnPropertyNames:Oe,getOwnPropertySymbols:Ue,getPrototypeOf:Ge}=Object,V=globalThis,fe=V.trustedTypes,Me=fe?fe.emptyScript:"",Te=V.reactiveElementPolyfillSupport,M=(i,e)=>i,T={toAttribute(i,e){switch(e){case Boolean:i=i?Me:null;break;case Object:case Array:i=i==null?i:JSON.stringify(i)}return i},fromAttribute(i,e){let t=i;switch(e){case Boolean:t=i!==null;break;case Number:t=i===null?null:Number(i);break;case Object:case Array:try{t=JSON.parse(i)}catch{t=null}}return t}},Y=(i,e)=>!Re(i,e),me={attribute:!0,type:String,converter:T,reflect:!1,useDefault:!1,hasChanged:Y};Symbol.metadata??=Symbol("metadata"),V.litPropertyMetadata??=new WeakMap;var $=class extends HTMLElement{static addInitializer(e){this._$Ei(),(this.l??=[]).push(e)}static get observedAttributes(){return this.finalize(),this._$Eh&&[...this._$Eh.keys()]}static createProperty(e,t=me){if(t.state&&(t.attribute=!1),this._$Ei(),this.prototype.hasOwnProperty(e)&&((t=Object.create(t)).wrapped=!0),this.elementProperties.set(e,t),!t.noAccessor){let s=Symbol(),r=this.getPropertyDescriptor(e,s,t);r!==void 0&&Ie(this.prototype,e,r)}}static getPropertyDescriptor(e,t,s){let{get:r,set:o}=Ne(this.prototype,e)??{get(){return this[t]},set(n){this[t]=n}};return{get:r,set(n){let d=r?.call(this);o?.call(this,n),this.requestUpdate(e,d,s)},configurable:!0,enumerable:!0}}static getPropertyOptions(e){return this.elementProperties.get(e)??me}static _$Ei(){if(this.hasOwnProperty(M("elementProperties")))return;let e=Ge(this);e.finalize(),e.l!==void 0&&(this.l=[...e.l]),this.elementProperties=new Map(e.elementProperties)}static finalize(){if(this.hasOwnProperty(M("finalized")))return;if(this.finalized=!0,this._$Ei(),this.hasOwnProperty(M("properties"))){let t=this.properties,s=[...Oe(t),...Ue(t)];for(let r of s)this.createProperty(r,t[r])}let e=this[Symbol.metadata];if(e!==null){let t=litPropertyMetadata.get(e);if(t!==void 0)for(let[s,r]of t)this.elementProperties.set(s,r)}this._$Eh=new Map;for(let[t,s]of this.elementProperties){let r=this._$Eu(t,s);r!==void 0&&this._$Eh.set(r,t)}this.elementStyles=this.finalizeStyles(this.styles)}static finalizeStyles(e){let t=[];if(Array.isArray(e)){let s=new Set(e.flat(1/0).reverse());for(let r of s)t.unshift(Z(r))}else e!==void 0&&t.push(Z(e));return t}static _$Eu(e,t){let s=t.attribute;return s===!1?void 0:typeof s=="string"?s:typeof e=="string"?e.toLowerCase():void 0}constructor(){super(),this._$Ep=void 0,this.isUpdatePending=!1,this.hasUpdated=!1,this._$Em=null,this._$Ev()}_$Ev(){this._$ES=new Promise(e=>this.enableUpdating=e),this._$AL=new Map,this._$E_(),this.requestUpdate(),this.constructor.l?.forEach(e=>e(this))}addController(e){(this._$EO??=new Set).add(e),this.renderRoot!==void 0&&this.isConnected&&e.hostConnected?.()}removeController(e){this._$EO?.delete(e)}_$E_(){let e=new Map,t=this.constructor.elementProperties;for(let s of t.keys())this.hasOwnProperty(s)&&(e.set(s,this[s]),delete this[s]);e.size>0&&(this._$Ep=e)}createRenderRoot(){let e=this.shadowRoot??this.attachShadow(this.constructor.shadowRootOptions);return he(e,this.constructor.elementStyles),e}connectedCallback(){this.renderRoot??=this.createRenderRoot(),this.enableUpdating(!0),this._$EO?.forEach(e=>e.hostConnected?.())}enableUpdating(e){}disconnectedCallback(){this._$EO?.forEach(e=>e.hostDisconnected?.())}attributeChangedCallback(e,t,s){this._$AK(e,s)}_$ET(e,t){let s=this.constructor.elementProperties.get(e),r=this.constructor._$Eu(e,s);if(r!==void 0&&s.reflect===!0){let o=(s.converter?.toAttribute!==void 0?s.converter:T).toAttribute(t,s.type);this._$Em=e,o==null?this.removeAttribute(r):this.setAttribute(r,o),this._$Em=null}}_$AK(e,t){let s=this.constructor,r=s._$Eh.get(e);if(r!==void 0&&this._$Em!==r){let o=s.getPropertyOptions(r),n=typeof o.converter=="function"?{fromAttribute:o.converter}:o.converter?.fromAttribute!==void 0?o.converter:T;this._$Em=r;let d=n.fromAttribute(t,o.type);this[r]=d??this._$Ej?.get(r)??d,this._$Em=null}}requestUpdate(e,t,s,r=!1,o){if(e!==void 0){let n=this.constructor;if(r===!1&&(o=this[e]),s??=n.getPropertyOptions(e),!((s.hasChanged??Y)(o,t)||s.useDefault&&s.reflect&&o===this._$Ej?.get(e)&&!this.hasAttribute(n._$Eu(e,s))))return;this.C(e,t,s)}this.isUpdatePending===!1&&(this._$ES=this._$EP())}C(e,t,{useDefault:s,reflect:r,wrapped:o},n){s&&!(this._$Ej??=new Map).has(e)&&(this._$Ej.set(e,n??t??this[e]),o!==!0||n!==void 0)||(this._$AL.has(e)||(this.hasUpdated||s||(t=void 0),this._$AL.set(e,t)),r===!0&&this._$Em!==e&&(this._$Eq??=new Set).add(e))}async _$EP(){this.isUpdatePending=!0;try{await this._$ES}catch(t){Promise.reject(t)}let e=this.scheduleUpdate();return e!=null&&await e,!this.isUpdatePending}scheduleUpdate(){return this.performUpdate()}performUpdate(){if(!this.isUpdatePending)return;if(!this.hasUpdated){if(this.renderRoot??=this.createRenderRoot(),this._$Ep){for(let[r,o]of this._$Ep)this[r]=o;this._$Ep=void 0}let s=this.constructor.elementProperties;if(s.size>0)for(let[r,o]of s){let{wrapped:n}=o,d=this[r];n!==!0||this._$AL.has(r)||d===void 0||this.C(r,void 0,o,d)}}let e=!1,t=this._$AL;try{e=this.shouldUpdate(t),e?(this.willUpdate(t),this._$EO?.forEach(s=>s.hostUpdate?.()),this.update(t)):this._$EM()}catch(s){throw e=!1,this._$EM(),s}e&&this._$AE(t)}willUpdate(e){}_$AE(e){this._$EO?.forEach(t=>t.hostUpdated?.()),this.hasUpdated||(this.hasUpdated=!0,this.firstUpdated(e)),this.updated(e)}_$EM(){this._$AL=new Map,this.isUpdatePending=!1}get updateComplete(){return this.getUpdateComplete()}getUpdateComplete(){return this._$ES}shouldUpdate(e){return!0}update(e){this._$Eq&&=this._$Eq.forEach(t=>this._$ET(t,this[t])),this._$EM()}updated(e){}firstUpdated(e){}};$.elementStyles=[],$.shadowRootOptions={mode:"open"},$[M("elementProperties")]=new Map,$[M("finalized")]=new Map,Te?.({ReactiveElement:$}),(V.reactiveElementVersions??=[]).push("2.1.2");var oe=globalThis,ge=i=>i,K=oe.trustedTypes,ve=K?K.createPolicy("lit-html",{createHTML:i=>i}):void 0,Ae="$lit$",A=`lit$${Math.random().toFixed(9).slice(2)}$`,Ee="?"+A,He=`<${Ee}>`,S=document,j=()=>S.createComment(""),q=i=>i===null||typeof i!="object"&&typeof i!="function",ne=Array.isArray,je=i=>ne(i)||typeof i?.[Symbol.iterator]=="function",X=`[ 	
\f\r]`,H=/<(?:(!--|\/[^a-zA-Z])|(\/?[a-zA-Z][^>\s]*)|(\/?$))/g,be=/-->/g,_e=/>/g,C=RegExp(`>|${X}(?:([^\\s"'>=/]+)(${X}*=${X}*(?:[^ 	
\f\r"'\`<>=]|("|')|))|$)`,"g"),ye=/'/g,$e=/"/g,Ce=/^(?:script|style|textarea|title)$/i,ae=i=>(e,...t)=>({_$litType$:i,strings:e,values:t}),c=ae(1),Qe=ae(2),We=ae(3),k=Symbol.for("lit-noChange"),l=Symbol.for("lit-nothing"),xe=new WeakMap,w=S.createTreeWalker(S,129);function we(i,e){if(!ne(i)||!i.hasOwnProperty("raw"))throw Error("invalid template strings array");return ve!==void 0?ve.createHTML(e):e}var qe=(i,e)=>{let t=i.length-1,s=[],r,o=e===2?"<svg>":e===3?"<math>":"",n=H;for(let d=0;d<t;d++){let a=i[d],h,f,p=-1,_=0;for(;_<a.length&&(n.lastIndex=_,f=n.exec(a),f!==null);)_=n.lastIndex,n===H?f[1]==="!--"?n=be:f[1]!==void 0?n=_e:f[2]!==void 0?(Ce.test(f[2])&&(r=RegExp("</"+f[2],"g")),n=C):f[3]!==void 0&&(n=C):n===C?f[0]===">"?(n=r??H,p=-1):f[1]===void 0?p=-2:(p=n.lastIndex-f[2].length,h=f[1],n=f[3]===void 0?C:f[3]==='"'?$e:ye):n===$e||n===ye?n=C:n===be||n===_e?n=H:(n=C,r=void 0);let x=n===C&&i[d+1].startsWith("/>")?" ":"";o+=n===H?a+He:p>=0?(s.push(h),a.slice(0,p)+Ae+a.slice(p)+A+x):a+A+(p===-2?d:x)}return[we(i,o+(i[t]||"<?>")+(e===2?"</svg>":e===3?"</math>":"")),s]},z=class i{constructor({strings:e,_$litType$:t},s){let r;this.parts=[];let o=0,n=0,d=e.length-1,a=this.parts,[h,f]=qe(e,t);if(this.el=i.createElement(h,s),w.currentNode=this.el.content,t===2||t===3){let p=this.el.content.firstChild;p.replaceWith(...p.childNodes)}for(;(r=w.nextNode())!==null&&a.length<d;){if(r.nodeType===1){if(r.hasAttributes())for(let p of r.getAttributeNames())if(p.endsWith(Ae)){let _=f[n++],x=r.getAttribute(p).split(A),L=/([.?@])?(.*)/.exec(_);a.push({type:1,index:o,name:L[2],strings:x,ctor:L[1]==="."?te:L[1]==="?"?se:L[1]==="@"?re:U}),r.removeAttribute(p)}else p.startsWith(A)&&(a.push({type:6,index:o}),r.removeAttribute(p));if(Ce.test(r.tagName)){let p=r.textContent.split(A),_=p.length-1;if(_>0){r.textContent=K?K.emptyScript:"";for(let x=0;x<_;x++)r.append(p[x],j()),w.nextNode(),a.push({type:2,index:++o});r.append(p[_],j())}}}else if(r.nodeType===8)if(r.data===Ee)a.push({type:2,index:o});else{let p=-1;for(;(p=r.data.indexOf(A,p+1))!==-1;)a.push({type:7,index:o}),p+=A.length-1}o++}}static createElement(e,t){let s=S.createElement("template");return s.innerHTML=e,s}};function O(i,e,t=i,s){if(e===k)return e;let r=s!==void 0?t._$Co?.[s]:t._$Cl,o=q(e)?void 0:e._$litDirective$;return r?.constructor!==o&&(r?._$AO?.(!1),o===void 0?r=void 0:(r=new o(i),r._$AT(i,t,s)),s!==void 0?(t._$Co??=[])[s]=r:t._$Cl=r),r!==void 0&&(e=O(i,r._$AS(i,e.values),r,s)),e}var ee=class{constructor(e,t){this._$AV=[],this._$AN=void 0,this._$AD=e,this._$AM=t}get parentNode(){return this._$AM.parentNode}get _$AU(){return this._$AM._$AU}u(e){let{el:{content:t},parts:s}=this._$AD,r=(e?.creationScope??S).importNode(t,!0);w.currentNode=r;let o=w.nextNode(),n=0,d=0,a=s[0];for(;a!==void 0;){if(n===a.index){let h;a.type===2?h=new D(o,o.nextSibling,this,e):a.type===1?h=new a.ctor(o,a.name,a.strings,this,e):a.type===6&&(h=new ie(o,this,e)),this._$AV.push(h),a=s[++d]}n!==a?.index&&(o=w.nextNode(),n++)}return w.currentNode=S,r}p(e){let t=0;for(let s of this._$AV)s!==void 0&&(s.strings!==void 0?(s._$AI(e,s,t),t+=s.strings.length-2):s._$AI(e[t])),t++}},D=class i{get _$AU(){return this._$AM?._$AU??this._$Cv}constructor(e,t,s,r){this.type=2,this._$AH=l,this._$AN=void 0,this._$AA=e,this._$AB=t,this._$AM=s,this.options=r,this._$Cv=r?.isConnected??!0}get parentNode(){let e=this._$AA.parentNode,t=this._$AM;return t!==void 0&&e?.nodeType===11&&(e=t.parentNode),e}get startNode(){return this._$AA}get endNode(){return this._$AB}_$AI(e,t=this){e=O(this,e,t),q(e)?e===l||e==null||e===""?(this._$AH!==l&&this._$AR(),this._$AH=l):e!==this._$AH&&e!==k&&this._(e):e._$litType$!==void 0?this.$(e):e.nodeType!==void 0?this.T(e):je(e)?this.k(e):this._(e)}O(e){return this._$AA.parentNode.insertBefore(e,this._$AB)}T(e){this._$AH!==e&&(this._$AR(),this._$AH=this.O(e))}_(e){this._$AH!==l&&q(this._$AH)?this._$AA.nextSibling.data=e:this.T(S.createTextNode(e)),this._$AH=e}$(e){let{values:t,_$litType$:s}=e,r=typeof s=="number"?this._$AC(e):(s.el===void 0&&(s.el=z.createElement(we(s.h,s.h[0]),this.options)),s);if(this._$AH?._$AD===r)this._$AH.p(t);else{let o=new ee(r,this),n=o.u(this.options);o.p(t),this.T(n),this._$AH=o}}_$AC(e){let t=xe.get(e.strings);return t===void 0&&xe.set(e.strings,t=new z(e)),t}k(e){ne(this._$AH)||(this._$AH=[],this._$AR());let t=this._$AH,s,r=0;for(let o of e)r===t.length?t.push(s=new i(this.O(j()),this.O(j()),this,this.options)):s=t[r],s._$AI(o),r++;r<t.length&&(this._$AR(s&&s._$AB.nextSibling,r),t.length=r)}_$AR(e=this._$AA.nextSibling,t){for(this._$AP?.(!1,!0,t);e!==this._$AB;){let s=ge(e).nextSibling;ge(e).remove(),e=s}}setConnected(e){this._$AM===void 0&&(this._$Cv=e,this._$AP?.(e))}},U=class{get tagName(){return this.element.tagName}get _$AU(){return this._$AM._$AU}constructor(e,t,s,r,o){this.type=1,this._$AH=l,this._$AN=void 0,this.element=e,this.name=t,this._$AM=r,this.options=o,s.length>2||s[0]!==""||s[1]!==""?(this._$AH=Array(s.length-1).fill(new String),this.strings=s):this._$AH=l}_$AI(e,t=this,s,r){let o=this.strings,n=!1;if(o===void 0)e=O(this,e,t,0),n=!q(e)||e!==this._$AH&&e!==k,n&&(this._$AH=e);else{let d=e,a,h;for(e=o[0],a=0;a<o.length-1;a++)h=O(this,d[s+a],t,a),h===k&&(h=this._$AH[a]),n||=!q(h)||h!==this._$AH[a],h===l?e=l:e!==l&&(e+=(h??"")+o[a+1]),this._$AH[a]=h}n&&!r&&this.j(e)}j(e){e===l?this.element.removeAttribute(this.name):this.element.setAttribute(this.name,e??"")}},te=class extends U{constructor(){super(...arguments),this.type=3}j(e){this.element[this.name]=e===l?void 0:e}},se=class extends U{constructor(){super(...arguments),this.type=4}j(e){this.element.toggleAttribute(this.name,!!e&&e!==l)}},re=class extends U{constructor(e,t,s,r,o){super(e,t,s,r,o),this.type=5}_$AI(e,t=this){if((e=O(this,e,t,0)??l)===k)return;let s=this._$AH,r=e===l&&s!==l||e.capture!==s.capture||e.once!==s.once||e.passive!==s.passive,o=e!==l&&(s===l||r);r&&this.element.removeEventListener(this.name,this,s),o&&this.element.addEventListener(this.name,this,e),this._$AH=e}handleEvent(e){typeof this._$AH=="function"?this._$AH.call(this.options?.host??this.element,e):this._$AH.handleEvent(e)}},ie=class{constructor(e,t,s){this.element=e,this.type=6,this._$AN=void 0,this._$AM=t,this.options=s}get _$AU(){return this._$AM._$AU}_$AI(e){O(this,e)}};var ze=oe.litHtmlPolyfillSupport;ze?.(z,D),(oe.litHtmlVersions??=[]).push("3.3.3");var Se=(i,e,t)=>{let s=t?.renderBefore??e,r=s._$litPart$;if(r===void 0){let o=t?.renderBefore??null;s._$litPart$=r=new D(e.insertBefore(j(),o),o,void 0,t??{})}return r._$AI(i),r};var de=globalThis,m=class extends ${constructor(){super(...arguments),this.renderOptions={host:this},this._$Do=void 0}createRenderRoot(){let e=super.createRenderRoot();return this.renderOptions.renderBefore??=e.firstChild,e}update(e){let t=this.render();this.hasUpdated||(this.renderOptions.isConnected=this.isConnected),super.update(e),this._$Do=Se(t,this.renderRoot,this.renderOptions)}connectedCallback(){super.connectedCallback(),this._$Do?.setConnected(!0)}disconnectedCallback(){super.disconnectedCallback(),this._$Do?.setConnected(!1)}render(){return k}};m._$litElement$=!0,m.finalized=!0,de.litElementHydrateSupport?.({LitElement:m});var De=de.litElementPolyfillSupport;De?.({LitElement:m});(de.litElementVersions??=[]).push("4.2.2");var E=i=>(e,t)=>{t!==void 0?t.addInitializer(()=>{customElements.define(i,e)}):customElements.define(i,e)};var Le={attribute:!0,type:String,converter:T,reflect:!1,hasChanged:Y},Be=(i=Le,e,t)=>{let{kind:s,metadata:r}=t,o=globalThis.litPropertyMetadata.get(r);if(o===void 0&&globalThis.litPropertyMetadata.set(r,o=new Map),s==="setter"&&((i=Object.create(i)).wrapped=!0),o.set(t.name,i),s==="accessor"){let{name:n}=t;return{set(d){let a=e.get.call(this);e.set.call(this,d),this.requestUpdate(n,a,i,!0,d)},init(d){return d!==void 0&&this.C(n,void 0,i,d),d}}}if(s==="setter"){let{name:n}=t;return function(d){let a=this[n];e.call(this,d),this.requestUpdate(n,a,i,!0,d)}}throw Error("Unsupported decorator location: "+s)};function v(i){return(e,t)=>typeof t=="object"?Be(i,e,t):((s,r,o)=>{let n=r.hasOwnProperty(o);return r.constructor.createProperty(o,s),n?Object.getOwnPropertyDescriptor(r,o):void 0})(i,e,t)}function b(i){return v({...i,state:!0,attribute:!1})}var ce="/api/connectors/lifecycle/credential-form";async function P(i){let e=await fetch(`${ce}/setup-graph?connector=${encodeURIComponent(i)}`);if(!e.ok)throw new Error(`Setup graph fetch failed: ${e.status}`);return e.json()}async function le(i,e){let t=await fetch(`${ce}/delete-credential?connector=${encodeURIComponent(i)}&field=${encodeURIComponent(e)}`,{method:"POST"});if(!t.ok)throw new Error(`Credential delete failed: ${t.status}`)}async function Q(i,e){let t=await fetch(`${ce}/submit-credentials-for?connector=${encodeURIComponent(i)}`,{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify(e)});if(!t.ok)throw new Error(`Credential submission failed: ${t.status}`);return t.json()}var R=class extends m{constructor(){super(...arguments);this.fields=[];this._submitting=!1}resetSubmitting(){this._submitting=!1}_handleSubmit(t){t.preventDefault();let s=t.target,r=new FormData(s),o={};for(let[n,d]of r.entries())typeof d=="string"&&d.trim()&&(o[n]=d.trim());this._submitting=!0,this.dispatchEvent(new CustomEvent("credential-submit",{bubbles:!0,composed:!0,detail:{values:o}}))}_sourceLabel(t){switch(t){case"config":return"from config";case"environment":return"from environment";default:return""}}render(){let t=this.fields.some(s=>!s.readOnly);return c`
      <form @submit=${this._handleSubmit}>
        ${this.fields.map(s=>c`
          <div class="form-group">
            <label class="${s.required&&!s.readOnly?"required":""}">
              ${s.label}
              ${s.readOnly&&s.source?c`<span class="source-badge">${this._sourceLabel(s.source)}</span>`:""}
            </label>
            ${s.help?c`<div class="help">${s.help}</div>`:""}
            <input
              name=${s.name}
              type=${s.type==="password"?"password":"text"}
              ?required=${s.required&&!s.readOnly}
              ?disabled=${s.readOnly}
              placeholder=${s.placeholder??""}
              .value=${s.value??""}
            />
          </div>
        `)}
        <button type="submit" ?disabled=${this._submitting}>
          ${this._submitting?"Saving...":t?"Save credentials":"Continue"}
        </button>
      </form>
    `}};R.styles=y`
    :host { display: block; }
    .form-group { margin-bottom: 16px; }
    label { display: block; font-weight: 500; margin-bottom: 4px; font-size: 14px; }
    .help { font-size: 12px; color: var(--setup-muted, #666); margin-bottom: 4px; }
    input {
      width: 100%; box-sizing: border-box; padding: 8px 12px;
      border: 1px solid var(--setup-border, #ccc); border-radius: 6px;
      font-size: 14px; font-family: inherit;
    }
    input:focus { outline: none; border-color: var(--setup-accent, #2563eb); box-shadow: 0 0 0 2px rgba(37,99,235,0.15); }
    input:disabled {
      background: var(--setup-bg-subtle, #f9fafb); color: var(--setup-muted, #666);
      cursor: not-allowed;
    }
    .required::after { content: ' *'; color: var(--setup-danger, #dc2626); }
    .source-badge {
      display: inline-block; margin-left: 8px; padding: 1px 8px;
      background: var(--setup-info-bg, #eff6ff); color: var(--setup-info, #2563eb);
      border-radius: 10px; font-size: 11px; font-weight: 500;
    }
    button {
      padding: 10px 20px; background: var(--setup-accent, #2563eb); color: #fff;
      border: none; border-radius: 6px; font-size: 14px; cursor: pointer; font-family: inherit;
    }
    button:hover { opacity: 0.9; }
    button:disabled { opacity: 0.5; cursor: not-allowed; }
  `,u([v({attribute:!1})],R.prototype,"fields",2),u([b()],R.prototype,"_submitting",2),R=u([E("setup-credential-form")],R);var I=class extends m{constructor(){super(...arguments);this.candidates=[];this._expandedManual=null}_selectReadyProvider(t,s){this.dispatchEvent(new CustomEvent("provider-ready",{bubbles:!0,composed:!0,detail:{goalName:t,connectorId:s}}))}_selectProvider(t,s){this.dispatchEvent(new CustomEvent("candidate-select",{bubbles:!0,composed:!0,detail:{goalName:t,connectorId:s}}))}_toggleManual(t){this._expandedManual=this._expandedManual===t?null:t}_submitManual(t,s){t.preventDefault();let o=t.target.querySelector("input");o?.value.trim()&&this.dispatchEvent(new CustomEvent("manual-submit",{bubbles:!0,composed:!0,detail:{goalName:s,value:o.value.trim()}}))}render(){return c`${this.candidates.map(t=>c`
      <div class="candidate ${t.available?"candidate--available":"candidate--unavailable"}"
           @click=${t.available?()=>this._toggleManual(t.goalName):l}>
        <div class="candidate-name">${t.description??t.goalName}</div>
        ${!t.available&&t.unmetRequires.length>0?c`
          <div class="unmet">
            <span class="unmet-label">Requires:</span> ${t.unmetRequires.join(", ")}
          </div>
        `:l}
        ${t.available&&this._expandedManual===t.goalName?c`
          <form class="manual-form" @click=${s=>s.stopPropagation()} @submit=${s=>this._submitManual(s,t.goalName)}>
            <input type="text" placeholder="e.g. +447700900001" required />
            <button type="submit">Use this number</button>
          </form>
        `:l}
        ${t.providers.length>0?c`
          <div>
            ${t.providers.map(s=>c`
              <span class="provider-pill ${s.status==="READY"?"provider-pill--ready provider-pill--actionable":""}"
                    @click=${r=>{r.stopPropagation(),s.status==="READY"?this._selectReadyProvider(t.goalName,s.connectorId):this._selectProvider(t.goalName,s.connectorId)}}>
                ${s.status==="READY"?"\u2713 ":""}${s.label??s.connectorId}${s.status==="READY"?" \u2014 Use":""}
              </span>
            `)}
          </div>
        `:l}
      </div>
    `)}`}};I.styles=y`
    :host { display: block; }
    .candidate { border: 1px solid var(--setup-border, #e5e7eb); border-radius: 8px; padding: 16px; margin-bottom: 12px; cursor: default; }
    .candidate--available { border-left: 3px solid var(--setup-success, #16a34a); cursor: pointer; }
    .candidate--available:hover { background: var(--setup-bg-hover, #f9fafb); }
    .candidate--unavailable { border-left: 3px solid var(--setup-muted, #9ca3af); opacity: 0.7; }
    .candidate-name { font-weight: 600; font-size: 14px; margin-bottom: 4px; }
    .candidate-desc { font-size: 13px; color: var(--setup-muted, #666); margin-bottom: 8px; }
    .unmet { font-size: 12px; color: var(--setup-danger, #dc2626); margin-bottom: 8px; }
    .unmet-label { font-weight: 500; }
    .manual-form { margin-top: 8px; display: flex; gap: 8px; align-items: center; }
    .manual-form input {
      flex: 1; padding: 8px 12px; border: 1px solid var(--setup-border, #ccc);
      border-radius: 6px; font-size: 14px; font-family: inherit;
    }
    .manual-form input:focus { outline: none; border-color: var(--setup-accent, #2563eb); }
    .manual-form button {
      padding: 8px 16px; background: var(--setup-accent, #2563eb); color: #fff;
      border: none; border-radius: 6px; font-size: 13px; cursor: pointer; white-space: nowrap;
    }
    .provider-pill {
      display: inline-block; padding: 4px 10px; border-radius: 12px; font-size: 12px;
      background: var(--setup-bg-subtle, #f3f4f6); margin-right: 6px; margin-top: 4px; cursor: pointer;
      border: 1px solid var(--setup-border, #e5e7eb);
    }
    .provider-pill:hover { background: var(--setup-accent, #2563eb); color: #fff; border-color: var(--setup-accent, #2563eb); }
    .provider-pill--ready {
      background: var(--setup-success-bg, #f0fdf4); border-color: var(--setup-success, #16a34a);
      color: var(--setup-success, #16a34a); cursor: default;
    }
    .provider-pill--actionable { cursor: pointer; }
    .provider-pill--ready:hover { background: var(--setup-success, #16a34a); color: #fff; border-color: var(--setup-success, #16a34a); }
  `,u([v({attribute:!1})],I.prototype,"candidates",2),u([b()],I.prototype,"_expandedManual",2),I=u([E("setup-candidate-list")],I);var N=class extends m{constructor(){super(...arguments);this.type="setup";this.message=""}render(){let t=this.type==="ready"?"\u2713":"\u2699";return c`<div class="content"><span class="icon">${t}</span> ${this.message}</div>`}};N.styles=y`
    :host { display: block; padding: 16px; border-radius: 8px; }
    :host([type="ready"]) { background: var(--setup-success-bg, #f0fdf4); color: var(--setup-success, #16a34a); }
    :host([type="setup"]) { background: var(--setup-info-bg, #eff6ff); color: var(--setup-accent, #2563eb); }
    .icon { font-size: 20px; margin-right: 8px; }
    .content { display: flex; align-items: center; font-size: 14px; }
  `,u([v()],N.prototype,"type",2),u([v()],N.prototype,"message",2),N=u([E("setup-status")],N);var g=class extends m{constructor(){super(...arguments);this.connectorId="";this._graph=null;this._activeConnectorId="";this._ancestorStack=[];this._selectedGoalId=null;this._loading=!0;this._error=""}connectedCallback(){super.connectedCallback(),this._loadGraph()}async _loadGraph(){try{this._loading=!0,this._error="",this._graph=await P(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[]}catch(t){this._error=t instanceof Error?t.message:"Failed to load setup status"}finally{this._loading=!1}}_findNode(t){return this._graph?t===this._graph.connectorId?this._graph:this._findInDeps(this._graph.dependencies,t):null}_findInDeps(t,s){for(let r of t){if(r.connectorId===s)return r;let o=this._findInDeps(r.dependencies,s);if(o)return o}return null}_expandTo(t){let s=this._ancestorStack.findIndex(r=>r.connectorId===t);s>=0&&(this._ancestorStack=this._ancestorStack.slice(0,s),this._activeConnectorId=t)}async _drillInto(t){let s=this._findNode(this._activeConnectorId);if(s){if(this._ancestorStack=[...this._ancestorStack,{connectorId:this._activeConnectorId,status:s.status,goals:s.goals,dependencies:s.dependencies}],!this._findNode(t)){let r=await P(t);this._graph&&(this._graph={...this._graph,dependencies:[...this._graph.dependencies,{connectorId:r.connectorId,reason:"provider",status:r.status,goals:r.goals,activeGoal:r.activeGoal,dependencies:r.dependencies}]})}this._activeConnectorId=t}}async _handleCredentialSubmit(t){let{values:s}=t.detail;try{await Q(this._activeConnectorId,s),this._graph=await P(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[],this._selectedGoalId=null}catch{let r=this.renderRoot.querySelector("setup-credential-form");r&&r.resetSubmitting()}}async _handleManualSubmit(t){let{goalName:s,value:r}=t.detail;try{await Q(this._activeConnectorId,{number:r}),this._graph=await P(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[],this._selectedGoalId=null}catch{}}async _handleProviderReady(t,s){try{await Q(this._activeConnectorId,{number:`via:${s}`,provider:s}),this._graph=await P(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[],this._selectedGoalId=null}catch{}}_handleProviderReadyEvent(t){let{goalName:s,connectorId:r}=t.detail;this._handleProviderReady(s,r)}_handleCandidateSelect(t){let{connectorId:s}=t.detail;this._drillInto(s)}_statusSummary(t){switch(t){case"READY":return"configured";case"SETUP_REQUIRED":return"needs setup";case"ERROR":return"error";default:return t}}_renderCollapsedRow(t){return c`
      <div class="collapsed-row" @click=${()=>this._expandTo(t.connectorId)}>
        <span class="collapse-icon">▸</span>
        <span class="connector-name">${t.connectorId}</span>
        <span class="connector-summary">— ${this._statusSummary(t.status)}</span>
        <span class="dep-badges">
          ${t.dependencies.map(s=>c`
            <span class="dep-badge ${s.status==="READY"?"dep-badge--ready":"dep-badge--setup"}">
              ${s.connectorId}
            </span>
          `)}
        </span>
      </div>
    `}_handleGoalClick(t){this._selectedGoalId=t}_renderGoalSidebar(t){let s=o=>o.status==="satisfied"||o.status==="active",r=this._selectedGoalId;return c`
      <nav class="sidebar" aria-label="Goal steps">
        ${t.map(o=>c`
          <div class="sidebar-step ${s(o)?"sidebar-step--clickable":""} ${r===o.id?"sidebar-step--selected":""}"
               @click=${s(o)?()=>this._handleGoalClick(o.id):l}>
            <span class="dot dot--${o.status}"></span>
            <span class="step-label ${o.status==="pending"||o.status==="blocked"?"step-label--muted":""}">${o.label}</span>
          </div>
        `)}
      </nav>
    `}_renderActiveContent(t){if(!t)return c`<setup-status type="ready" message="All goals satisfied"></setup-status>`;switch(t.type){case"credentials":return c`<setup-credential-form
          .fields=${t.fields??[]}
          @credential-submit=${this._handleCredentialSubmit}
        ></setup-credential-form>`;case"capability":return t.candidates&&t.candidates.length>0?c`<setup-candidate-list
            .candidates=${t.candidates}
            @candidate-select=${this._handleCandidateSelect}
            @manual-submit=${this._handleManualSubmit}
            @provider-ready=${this._handleProviderReadyEvent}
          ></setup-candidate-list>`:c`<div>Waiting for a provider to be configured...</div>`;case"connectivity":{let s=t.connectivity;if(!s)return l;let r=s.status==="connected";return c`
          <div class="connectivity-check">
            <div class="connectivity-icon ${r?"connectivity--ok":"connectivity--error"}">
              ${r?"\u2713":"\u2717"}
            </div>
            <div class="connectivity-message">${s.message}</div>
            ${s.retryable?c`
              <button class="change-btn" @click=${()=>this._loadGraph()}>Retry</button>
            `:""}
          </div>
        `}case"setup":return c`<setup-status type="setup" message="Run the setup playbook to complete configuration"></setup-status>`;case"ready":return c`<setup-status type="ready" message="Connector is ready"></setup-status>`;default:return l}}_renderSatisfiedSummary(t){return c`
      <div class="satisfied-summary">
        <div class="summary-label">${t.label}</div>
        <div class="summary-value">✓ ${t.description||"Configured"}</div>
        <button class="change-btn" @click=${()=>this._handleChangeGoal(t.id)}>Change</button>
      </div>
    `}async _handleChangeGoal(t){let s=this._findNode(this._activeConnectorId);if(!(!s||!s.goals.find(o=>o.id===t))){if(t.startsWith("capability:")){for(let n of s._satisfiedWhenProbes??[])n.field&&await le(this._activeConnectorId,n.field);let o=t.substring(11);await le(this._activeConnectorId,o.includes("number")?"number":o)}this._graph=await P(this.connectorId),this._selectedGoalId=null}}_buildContentForGoal(t,s){let r=s.goals.find(o=>o.id===t);return r?t===s.activeGoal?.id?s.activeGoal:r.status==="satisfied"&&t.startsWith("credentials:")?s.activeGoal?.type==="credentials"?s.activeGoal:{id:t,type:"credentials",fields:[],providers:null,candidates:null,steps:null}:null:null}render(){if(this._loading)return c`<div class="loading">Loading setup status...</div>`;if(this._error)return c`<div class="error">${this._error}</div>`;if(!this._graph)return l;let t=this._findNode(this._activeConnectorId);if(!t)return c`<div class="error">Connector not found in graph</div>`;let s=!!(this._selectedGoalId&&this._selectedGoalId!==t.activeGoal?.id),r=s?this._buildContentForGoal(this._selectedGoalId,t):t.activeGoal,o=s&&!r?t.goals.find(n=>n.id===this._selectedGoalId):null;return c`
      ${this._ancestorStack.map(n=>this._renderCollapsedRow(n))}
      <div class="active-panel">
        <div class="active-header">${this._activeConnectorId}</div>
        <div class="goal-sidebar">
          ${this._renderGoalSidebar(t.goals)}
          <div class="content">
            ${o?this._renderSatisfiedSummary(o):this._renderActiveContent(r)}
          </div>
        </div>
      </div>
    `}};g.styles=y`
    :host { display: block; font-family: system-ui, -apple-system, sans-serif; }

    .loading { text-align: center; padding: 32px; color: var(--setup-muted, #666); }
    .error { padding: 16px; background: var(--setup-danger-bg, #fef2f2); color: var(--setup-danger, #dc2626); border-radius: 8px; }

    .collapsed-row {
      display: flex; align-items: center; gap: 8px; padding: 12px 16px;
      background: var(--setup-bg-subtle, #f9fafb); border: 1px solid var(--setup-border, #e5e7eb);
      border-radius: 8px; margin-bottom: 8px; cursor: pointer; font-size: 14px;
      transition: background 0.15s;
    }
    .collapsed-row:hover { background: var(--setup-bg-hover, #f3f4f6); }
    .collapse-icon { color: var(--setup-muted, #9ca3af); font-size: 12px; }
    .connector-name { font-weight: 600; }
    .connector-summary { color: var(--setup-muted, #666); }
    .dep-badges { margin-left: 12px; display: flex; gap: 4px; }
    .dep-badge {
      display: inline-block; padding: 2px 8px; border-radius: 10px; font-size: 11px; font-weight: 500;
    }
    .dep-badge--setup { background: var(--setup-warning-bg, #fffbeb); color: var(--setup-warning, #d97706); }
    .dep-badge--ready { background: var(--setup-success-bg, #f0fdf4); color: var(--setup-success, #16a34a); }

    .active-panel { border: 1px solid var(--setup-border, #e5e7eb); border-radius: 8px; padding: 20px; }
    .active-header { font-size: 18px; font-weight: 600; margin-bottom: 16px; }

    .goal-sidebar { display: flex; gap: 24px; }
    .sidebar { width: 200px; flex-shrink: 0; }
    .sidebar-step {
      display: flex; align-items: center; gap: 8px; padding: 6px 0; font-size: 13px;
    }
    .sidebar-step--clickable { cursor: pointer; }
    .sidebar-step--clickable:hover .step-label { color: var(--setup-accent, #2563eb); }
    .sidebar-step--selected { background: var(--setup-bg-hover, #f3f4f6); border-radius: 4px; padding: 6px 8px; margin: 0 -8px; }
    .dot { width: 8px; height: 8px; border-radius: 50%; flex-shrink: 0; }
    .dot--satisfied { background: var(--setup-success, #16a34a); }
    .dot--active { background: var(--setup-accent, #2563eb); }
    .dot--blocked { background: var(--setup-danger, #dc2626); }
    .dot--pending { background: var(--setup-muted, #d1d5db); }
    .dot--error { background: var(--setup-danger, #dc2626); }
    .step-label { color: var(--setup-text, #374151); }
    .step-label--muted { color: var(--setup-muted, #9ca3af); }
    .content { flex: 1; min-width: 0; }

    .connectivity-check { display: flex; align-items: center; gap: 12px; padding: 16px; border-radius: 8px; }
    .connectivity-icon { font-size: 20px; font-weight: 700; width: 32px; height: 32px; display: flex; align-items: center; justify-content: center; border-radius: 50%; }
    .connectivity--ok { background: var(--setup-success-bg, #f0fdf4); color: var(--setup-success, #16a34a); }
    .connectivity--error { background: var(--setup-danger-bg, #fef2f2); color: var(--setup-danger, #dc2626); }
    .connectivity-message { flex: 1; font-size: 14px; }

    .satisfied-summary { padding: 16px; border-radius: 8px; background: var(--setup-success-bg, #f0fdf4); }
    .satisfied-summary .summary-label { font-size: 13px; color: var(--setup-muted, #666); margin-bottom: 4px; }
    .satisfied-summary .summary-value { font-size: 16px; font-weight: 500; color: var(--setup-success, #16a34a); margin-bottom: 12px; }
    .change-btn {
      padding: 6px 14px; background: none; border: 1px solid var(--setup-border, #d1d5db);
      border-radius: 6px; font-size: 13px; cursor: pointer; color: var(--setup-text, #374151); font-family: inherit;
    }
    .change-btn:hover { background: var(--setup-bg-hover, #f3f4f6); }
  `,u([v({attribute:"connector-id"})],g.prototype,"connectorId",2),u([b()],g.prototype,"_graph",2),u([b()],g.prototype,"_activeConnectorId",2),u([b()],g.prototype,"_ancestorStack",2),u([b()],g.prototype,"_selectedGoalId",2),u([b()],g.prototype,"_loading",2),u([b()],g.prototype,"_error",2),g=u([E("setup-dependency-wizard")],g);export{g as SetupDependencyWizard};
/*! Bundled license information:

@lit/reactive-element/css-tag.js:
  (**
   * @license
   * Copyright 2019 Google LLC
   * SPDX-License-Identifier: BSD-3-Clause
   *)

@lit/reactive-element/reactive-element.js:
lit-html/lit-html.js:
lit-element/lit-element.js:
@lit/reactive-element/decorators/custom-element.js:
@lit/reactive-element/decorators/property.js:
@lit/reactive-element/decorators/state.js:
@lit/reactive-element/decorators/event-options.js:
@lit/reactive-element/decorators/base.js:
@lit/reactive-element/decorators/query.js:
@lit/reactive-element/decorators/query-all.js:
@lit/reactive-element/decorators/query-async.js:
@lit/reactive-element/decorators/query-assigned-nodes.js:
  (**
   * @license
   * Copyright 2017 Google LLC
   * SPDX-License-Identifier: BSD-3-Clause
   *)

lit-html/is-server.js:
  (**
   * @license
   * Copyright 2022 Google LLC
   * SPDX-License-Identifier: BSD-3-Clause
   *)

@lit/reactive-element/decorators/query-assigned-elements.js:
  (**
   * @license
   * Copyright 2021 Google LLC
   * SPDX-License-Identifier: BSD-3-Clause
   *)
*/
