var Pt=Object.defineProperty;var Rt=Object.getOwnPropertyDescriptor;var u=(o,t,e,s)=>{for(var r=s>1?void 0:s?Rt(t,e):t,i=o.length-1,n;i>=0;i--)(n=o[i])&&(r=(s?n(t,e,r):n(r))||r);return s&&r&&Pt(t,e,r),r};var B=globalThis,F=B.ShadowRoot&&(B.ShadyCSS===void 0||B.ShadyCSS.nativeShadow)&&"adoptedStyleSheets"in Document.prototype&&"replace"in CSSStyleSheet.prototype,X=Symbol(),pt=new WeakMap,M=class{constructor(t,e,s){if(this._$cssResult$=!0,s!==X)throw Error("CSSResult is not constructable. Use `unsafeCSS` or `css` instead.");this.cssText=t,this.t=e}get styleSheet(){let t=this.o,e=this.t;if(F&&t===void 0){let s=e!==void 0&&e.length===1;s&&(t=pt.get(e)),t===void 0&&((this.o=t=new CSSStyleSheet).replaceSync(this.cssText),s&&pt.set(e,t))}return t}toString(){return this.cssText}},ut=o=>new M(typeof o=="string"?o:o+"",void 0,X),y=(o,...t)=>{let e=o.length===1?o[0]:t.reduce((s,r,i)=>s+(n=>{if(n._$cssResult$===!0)return n.cssText;if(typeof n=="number")return n;throw Error("Value passed to 'css' function must be a 'css' function result: "+n+". Use 'unsafeCSS' to pass non-literal values, but take care to ensure page security.")})(r)+o[i+1],o[0]);return new M(e,o,X)},ht=(o,t)=>{if(F)o.adoptedStyleSheets=t.map(e=>e instanceof CSSStyleSheet?e:e.styleSheet);else for(let e of t){let s=document.createElement("style"),r=B.litNonce;r!==void 0&&s.setAttribute("nonce",r),s.textContent=e.cssText,o.appendChild(s)}},W=F?o=>o:o=>o instanceof CSSStyleSheet?(t=>{let e="";for(let s of t.cssRules)e+=s.cssText;return ut(e)})(o):o;var{is:It,defineProperty:Nt,getOwnPropertyDescriptor:Ot,getOwnPropertyNames:Ut,getOwnPropertySymbols:Mt,getPrototypeOf:Gt}=Object,V=globalThis,ft=V.trustedTypes,Tt=ft?ft.emptyScript:"",Ht=V.reactiveElementPolyfillSupport,G=(o,t)=>o,T={toAttribute(o,t){switch(t){case Boolean:o=o?Tt:null;break;case Object:case Array:o=o==null?o:JSON.stringify(o)}return o},fromAttribute(o,t){let e=o;switch(t){case Boolean:e=o!==null;break;case Number:e=o===null?null:Number(o);break;case Object:case Array:try{e=JSON.parse(o)}catch{e=null}}return e}},Y=(o,t)=>!It(o,t),mt={attribute:!0,type:String,converter:T,reflect:!1,useDefault:!1,hasChanged:Y};Symbol.metadata??=Symbol("metadata"),V.litPropertyMetadata??=new WeakMap;var $=class extends HTMLElement{static addInitializer(t){this._$Ei(),(this.l??=[]).push(t)}static get observedAttributes(){return this.finalize(),this._$Eh&&[...this._$Eh.keys()]}static createProperty(t,e=mt){if(e.state&&(e.attribute=!1),this._$Ei(),this.prototype.hasOwnProperty(t)&&((e=Object.create(e)).wrapped=!0),this.elementProperties.set(t,e),!e.noAccessor){let s=Symbol(),r=this.getPropertyDescriptor(t,s,e);r!==void 0&&Nt(this.prototype,t,r)}}static getPropertyDescriptor(t,e,s){let{get:r,set:i}=Ot(this.prototype,t)??{get(){return this[e]},set(n){this[e]=n}};return{get:r,set(n){let c=r?.call(this);i?.call(this,n),this.requestUpdate(t,c,s)},configurable:!0,enumerable:!0}}static getPropertyOptions(t){return this.elementProperties.get(t)??mt}static _$Ei(){if(this.hasOwnProperty(G("elementProperties")))return;let t=Gt(this);t.finalize(),t.l!==void 0&&(this.l=[...t.l]),this.elementProperties=new Map(t.elementProperties)}static finalize(){if(this.hasOwnProperty(G("finalized")))return;if(this.finalized=!0,this._$Ei(),this.hasOwnProperty(G("properties"))){let e=this.properties,s=[...Ut(e),...Mt(e)];for(let r of s)this.createProperty(r,e[r])}let t=this[Symbol.metadata];if(t!==null){let e=litPropertyMetadata.get(t);if(e!==void 0)for(let[s,r]of e)this.elementProperties.set(s,r)}this._$Eh=new Map;for(let[e,s]of this.elementProperties){let r=this._$Eu(e,s);r!==void 0&&this._$Eh.set(r,e)}this.elementStyles=this.finalizeStyles(this.styles)}static finalizeStyles(t){let e=[];if(Array.isArray(t)){let s=new Set(t.flat(1/0).reverse());for(let r of s)e.unshift(W(r))}else t!==void 0&&e.push(W(t));return e}static _$Eu(t,e){let s=e.attribute;return s===!1?void 0:typeof s=="string"?s:typeof t=="string"?t.toLowerCase():void 0}constructor(){super(),this._$Ep=void 0,this.isUpdatePending=!1,this.hasUpdated=!1,this._$Em=null,this._$Ev()}_$Ev(){this._$ES=new Promise(t=>this.enableUpdating=t),this._$AL=new Map,this._$E_(),this.requestUpdate(),this.constructor.l?.forEach(t=>t(this))}addController(t){(this._$EO??=new Set).add(t),this.renderRoot!==void 0&&this.isConnected&&t.hostConnected?.()}removeController(t){this._$EO?.delete(t)}_$E_(){let t=new Map,e=this.constructor.elementProperties;for(let s of e.keys())this.hasOwnProperty(s)&&(t.set(s,this[s]),delete this[s]);t.size>0&&(this._$Ep=t)}createRenderRoot(){let t=this.shadowRoot??this.attachShadow(this.constructor.shadowRootOptions);return ht(t,this.constructor.elementStyles),t}connectedCallback(){this.renderRoot??=this.createRenderRoot(),this.enableUpdating(!0),this._$EO?.forEach(t=>t.hostConnected?.())}enableUpdating(t){}disconnectedCallback(){this._$EO?.forEach(t=>t.hostDisconnected?.())}attributeChangedCallback(t,e,s){this._$AK(t,s)}_$ET(t,e){let s=this.constructor.elementProperties.get(t),r=this.constructor._$Eu(t,s);if(r!==void 0&&s.reflect===!0){let i=(s.converter?.toAttribute!==void 0?s.converter:T).toAttribute(e,s.type);this._$Em=t,i==null?this.removeAttribute(r):this.setAttribute(r,i),this._$Em=null}}_$AK(t,e){let s=this.constructor,r=s._$Eh.get(t);if(r!==void 0&&this._$Em!==r){let i=s.getPropertyOptions(r),n=typeof i.converter=="function"?{fromAttribute:i.converter}:i.converter?.fromAttribute!==void 0?i.converter:T;this._$Em=r;let c=n.fromAttribute(e,i.type);this[r]=c??this._$Ej?.get(r)??c,this._$Em=null}}requestUpdate(t,e,s,r=!1,i){if(t!==void 0){let n=this.constructor;if(r===!1&&(i=this[t]),s??=n.getPropertyOptions(t),!((s.hasChanged??Y)(i,e)||s.useDefault&&s.reflect&&i===this._$Ej?.get(t)&&!this.hasAttribute(n._$Eu(t,s))))return;this.C(t,e,s)}this.isUpdatePending===!1&&(this._$ES=this._$EP())}C(t,e,{useDefault:s,reflect:r,wrapped:i},n){s&&!(this._$Ej??=new Map).has(t)&&(this._$Ej.set(t,n??e??this[t]),i!==!0||n!==void 0)||(this._$AL.has(t)||(this.hasUpdated||s||(e=void 0),this._$AL.set(t,e)),r===!0&&this._$Em!==t&&(this._$Eq??=new Set).add(t))}async _$EP(){this.isUpdatePending=!0;try{await this._$ES}catch(e){Promise.reject(e)}let t=this.scheduleUpdate();return t!=null&&await t,!this.isUpdatePending}scheduleUpdate(){return this.performUpdate()}performUpdate(){if(!this.isUpdatePending)return;if(!this.hasUpdated){if(this.renderRoot??=this.createRenderRoot(),this._$Ep){for(let[r,i]of this._$Ep)this[r]=i;this._$Ep=void 0}let s=this.constructor.elementProperties;if(s.size>0)for(let[r,i]of s){let{wrapped:n}=i,c=this[r];n!==!0||this._$AL.has(r)||c===void 0||this.C(r,void 0,i,c)}}let t=!1,e=this._$AL;try{t=this.shouldUpdate(e),t?(this.willUpdate(e),this._$EO?.forEach(s=>s.hostUpdate?.()),this.update(e)):this._$EM()}catch(s){throw t=!1,this._$EM(),s}t&&this._$AE(e)}willUpdate(t){}_$AE(t){this._$EO?.forEach(e=>e.hostUpdated?.()),this.hasUpdated||(this.hasUpdated=!0,this.firstUpdated(t)),this.updated(t)}_$EM(){this._$AL=new Map,this.isUpdatePending=!1}get updateComplete(){return this.getUpdateComplete()}getUpdateComplete(){return this._$ES}shouldUpdate(t){return!0}update(t){this._$Eq&&=this._$Eq.forEach(e=>this._$ET(e,this[e])),this._$EM()}updated(t){}firstUpdated(t){}};$.elementStyles=[],$.shadowRootOptions={mode:"open"},$[G("elementProperties")]=new Map,$[G("finalized")]=new Map,Ht?.({ReactiveElement:$}),(V.reactiveElementVersions??=[]).push("2.1.2");var nt=globalThis,gt=o=>o,K=nt.trustedTypes,vt=K?K.createPolicy("lit-html",{createHTML:o=>o}):void 0,At="$lit$",A=`lit$${Math.random().toFixed(9).slice(2)}$`,Et="?"+A,jt=`<${Et}>`,S=document,j=()=>S.createComment(""),q=o=>o===null||typeof o!="object"&&typeof o!="function",at=Array.isArray,qt=o=>at(o)||typeof o?.[Symbol.iterator]=="function",tt=`[ 	
\f\r]`,H=/<(?:(!--|\/[^a-zA-Z])|(\/?[a-zA-Z][^>\s]*)|(\/?$))/g,bt=/-->/g,_t=/>/g,C=RegExp(`>|${tt}(?:([^\\s"'>=/]+)(${tt}*=${tt}*(?:[^ 	
\f\r"'\`<>=]|("|')|))|$)`,"g"),yt=/'/g,$t=/"/g,Ct=/^(?:script|style|textarea|title)$/i,dt=o=>(t,...e)=>({_$litType$:o,strings:t,values:e}),d=dt(1),Zt=dt(2),Xt=dt(3),k=Symbol.for("lit-noChange"),l=Symbol.for("lit-nothing"),xt=new WeakMap,w=S.createTreeWalker(S,129);function wt(o,t){if(!at(o)||!o.hasOwnProperty("raw"))throw Error("invalid template strings array");return vt!==void 0?vt.createHTML(t):t}var zt=(o,t)=>{let e=o.length-1,s=[],r,i=t===2?"<svg>":t===3?"<math>":"",n=H;for(let c=0;c<e;c++){let a=o[c],h,f,p=-1,_=0;for(;_<a.length&&(n.lastIndex=_,f=n.exec(a),f!==null);)_=n.lastIndex,n===H?f[1]==="!--"?n=bt:f[1]!==void 0?n=_t:f[2]!==void 0?(Ct.test(f[2])&&(r=RegExp("</"+f[2],"g")),n=C):f[3]!==void 0&&(n=C):n===C?f[0]===">"?(n=r??H,p=-1):f[1]===void 0?p=-2:(p=n.lastIndex-f[2].length,h=f[1],n=f[3]===void 0?C:f[3]==='"'?$t:yt):n===$t||n===yt?n=C:n===bt||n===_t?n=H:(n=C,r=void 0);let x=n===C&&o[c+1].startsWith("/>")?" ":"";i+=n===H?a+jt:p>=0?(s.push(h),a.slice(0,p)+At+a.slice(p)+A+x):a+A+(p===-2?c:x)}return[wt(o,i+(o[e]||"<?>")+(t===2?"</svg>":t===3?"</math>":"")),s]},z=class o{constructor({strings:t,_$litType$:e},s){let r;this.parts=[];let i=0,n=0,c=t.length-1,a=this.parts,[h,f]=zt(t,e);if(this.el=o.createElement(h,s),w.currentNode=this.el.content,e===2||e===3){let p=this.el.content.firstChild;p.replaceWith(...p.childNodes)}for(;(r=w.nextNode())!==null&&a.length<c;){if(r.nodeType===1){if(r.hasAttributes())for(let p of r.getAttributeNames())if(p.endsWith(At)){let _=f[n++],x=r.getAttribute(p).split(A),L=/([.?@])?(.*)/.exec(_);a.push({type:1,index:i,name:L[2],strings:x,ctor:L[1]==="."?st:L[1]==="?"?rt:L[1]==="@"?it:U}),r.removeAttribute(p)}else p.startsWith(A)&&(a.push({type:6,index:i}),r.removeAttribute(p));if(Ct.test(r.tagName)){let p=r.textContent.split(A),_=p.length-1;if(_>0){r.textContent=K?K.emptyScript:"";for(let x=0;x<_;x++)r.append(p[x],j()),w.nextNode(),a.push({type:2,index:++i});r.append(p[_],j())}}}else if(r.nodeType===8)if(r.data===Et)a.push({type:2,index:i});else{let p=-1;for(;(p=r.data.indexOf(A,p+1))!==-1;)a.push({type:7,index:i}),p+=A.length-1}i++}}static createElement(t,e){let s=S.createElement("template");return s.innerHTML=t,s}};function O(o,t,e=o,s){if(t===k)return t;let r=s!==void 0?e._$Co?.[s]:e._$Cl,i=q(t)?void 0:t._$litDirective$;return r?.constructor!==i&&(r?._$AO?.(!1),i===void 0?r=void 0:(r=new i(o),r._$AT(o,e,s)),s!==void 0?(e._$Co??=[])[s]=r:e._$Cl=r),r!==void 0&&(t=O(o,r._$AS(o,t.values),r,s)),t}var et=class{constructor(t,e){this._$AV=[],this._$AN=void 0,this._$AD=t,this._$AM=e}get parentNode(){return this._$AM.parentNode}get _$AU(){return this._$AM._$AU}u(t){let{el:{content:e},parts:s}=this._$AD,r=(t?.creationScope??S).importNode(e,!0);w.currentNode=r;let i=w.nextNode(),n=0,c=0,a=s[0];for(;a!==void 0;){if(n===a.index){let h;a.type===2?h=new D(i,i.nextSibling,this,t):a.type===1?h=new a.ctor(i,a.name,a.strings,this,t):a.type===6&&(h=new ot(i,this,t)),this._$AV.push(h),a=s[++c]}n!==a?.index&&(i=w.nextNode(),n++)}return w.currentNode=S,r}p(t){let e=0;for(let s of this._$AV)s!==void 0&&(s.strings!==void 0?(s._$AI(t,s,e),e+=s.strings.length-2):s._$AI(t[e])),e++}},D=class o{get _$AU(){return this._$AM?._$AU??this._$Cv}constructor(t,e,s,r){this.type=2,this._$AH=l,this._$AN=void 0,this._$AA=t,this._$AB=e,this._$AM=s,this.options=r,this._$Cv=r?.isConnected??!0}get parentNode(){let t=this._$AA.parentNode,e=this._$AM;return e!==void 0&&t?.nodeType===11&&(t=e.parentNode),t}get startNode(){return this._$AA}get endNode(){return this._$AB}_$AI(t,e=this){t=O(this,t,e),q(t)?t===l||t==null||t===""?(this._$AH!==l&&this._$AR(),this._$AH=l):t!==this._$AH&&t!==k&&this._(t):t._$litType$!==void 0?this.$(t):t.nodeType!==void 0?this.T(t):qt(t)?this.k(t):this._(t)}O(t){return this._$AA.parentNode.insertBefore(t,this._$AB)}T(t){this._$AH!==t&&(this._$AR(),this._$AH=this.O(t))}_(t){this._$AH!==l&&q(this._$AH)?this._$AA.nextSibling.data=t:this.T(S.createTextNode(t)),this._$AH=t}$(t){let{values:e,_$litType$:s}=t,r=typeof s=="number"?this._$AC(t):(s.el===void 0&&(s.el=z.createElement(wt(s.h,s.h[0]),this.options)),s);if(this._$AH?._$AD===r)this._$AH.p(e);else{let i=new et(r,this),n=i.u(this.options);i.p(e),this.T(n),this._$AH=i}}_$AC(t){let e=xt.get(t.strings);return e===void 0&&xt.set(t.strings,e=new z(t)),e}k(t){at(this._$AH)||(this._$AH=[],this._$AR());let e=this._$AH,s,r=0;for(let i of t)r===e.length?e.push(s=new o(this.O(j()),this.O(j()),this,this.options)):s=e[r],s._$AI(i),r++;r<e.length&&(this._$AR(s&&s._$AB.nextSibling,r),e.length=r)}_$AR(t=this._$AA.nextSibling,e){for(this._$AP?.(!1,!0,e);t!==this._$AB;){let s=gt(t).nextSibling;gt(t).remove(),t=s}}setConnected(t){this._$AM===void 0&&(this._$Cv=t,this._$AP?.(t))}},U=class{get tagName(){return this.element.tagName}get _$AU(){return this._$AM._$AU}constructor(t,e,s,r,i){this.type=1,this._$AH=l,this._$AN=void 0,this.element=t,this.name=e,this._$AM=r,this.options=i,s.length>2||s[0]!==""||s[1]!==""?(this._$AH=Array(s.length-1).fill(new String),this.strings=s):this._$AH=l}_$AI(t,e=this,s,r){let i=this.strings,n=!1;if(i===void 0)t=O(this,t,e,0),n=!q(t)||t!==this._$AH&&t!==k,n&&(this._$AH=t);else{let c=t,a,h;for(t=i[0],a=0;a<i.length-1;a++)h=O(this,c[s+a],e,a),h===k&&(h=this._$AH[a]),n||=!q(h)||h!==this._$AH[a],h===l?t=l:t!==l&&(t+=(h??"")+i[a+1]),this._$AH[a]=h}n&&!r&&this.j(t)}j(t){t===l?this.element.removeAttribute(this.name):this.element.setAttribute(this.name,t??"")}},st=class extends U{constructor(){super(...arguments),this.type=3}j(t){this.element[this.name]=t===l?void 0:t}},rt=class extends U{constructor(){super(...arguments),this.type=4}j(t){this.element.toggleAttribute(this.name,!!t&&t!==l)}},it=class extends U{constructor(t,e,s,r,i){super(t,e,s,r,i),this.type=5}_$AI(t,e=this){if((t=O(this,t,e,0)??l)===k)return;let s=this._$AH,r=t===l&&s!==l||t.capture!==s.capture||t.once!==s.once||t.passive!==s.passive,i=t!==l&&(s===l||r);r&&this.element.removeEventListener(this.name,this,s),i&&this.element.addEventListener(this.name,this,t),this._$AH=t}handleEvent(t){typeof this._$AH=="function"?this._$AH.call(this.options?.host??this.element,t):this._$AH.handleEvent(t)}},ot=class{constructor(t,e,s){this.element=t,this.type=6,this._$AN=void 0,this._$AM=e,this.options=s}get _$AU(){return this._$AM._$AU}_$AI(t){O(this,t)}};var Dt=nt.litHtmlPolyfillSupport;Dt?.(z,D),(nt.litHtmlVersions??=[]).push("3.3.3");var St=(o,t,e)=>{let s=e?.renderBefore??t,r=s._$litPart$;if(r===void 0){let i=e?.renderBefore??null;s._$litPart$=r=new D(t.insertBefore(j(),i),i,void 0,e??{})}return r._$AI(o),r};var ct=globalThis,m=class extends ${constructor(){super(...arguments),this.renderOptions={host:this},this._$Do=void 0}createRenderRoot(){let t=super.createRenderRoot();return this.renderOptions.renderBefore??=t.firstChild,t}update(t){let e=this.render();this.hasUpdated||(this.renderOptions.isConnected=this.isConnected),super.update(t),this._$Do=St(e,this.renderRoot,this.renderOptions)}connectedCallback(){super.connectedCallback(),this._$Do?.setConnected(!0)}disconnectedCallback(){super.disconnectedCallback(),this._$Do?.setConnected(!1)}render(){return k}};m._$litElement$=!0,m.finalized=!0,ct.litElementHydrateSupport?.({LitElement:m});var Lt=ct.litElementPolyfillSupport;Lt?.({LitElement:m});(ct.litElementVersions??=[]).push("4.2.2");var E=o=>(t,e)=>{e!==void 0?e.addInitializer(()=>{customElements.define(o,t)}):customElements.define(o,t)};var Bt={attribute:!0,type:String,converter:T,reflect:!1,hasChanged:Y},Ft=(o=Bt,t,e)=>{let{kind:s,metadata:r}=e,i=globalThis.litPropertyMetadata.get(r);if(i===void 0&&globalThis.litPropertyMetadata.set(r,i=new Map),s==="setter"&&((o=Object.create(o)).wrapped=!0),i.set(e.name,o),s==="accessor"){let{name:n}=e;return{set(c){let a=t.get.call(this);t.set.call(this,c),this.requestUpdate(n,a,o,!0,c)},init(c){return c!==void 0&&this.C(n,void 0,o,c),c}}}if(s==="setter"){let{name:n}=e;return function(c){let a=this[n];t.call(this,c),this.requestUpdate(n,a,o,!0,c)}}throw Error("Unsupported decorator location: "+s)};function b(o){return(t,e)=>typeof e=="object"?Ft(o,t,e):((s,r,i)=>{let n=r.hasOwnProperty(i);return r.constructor.createProperty(i,s),n?Object.getOwnPropertyDescriptor(r,i):void 0})(o,t,e)}function v(o){return b({...o,state:!0,attribute:!1})}var Q="/api/connectors/lifecycle/credential-form";async function P(o){let t=await fetch(`${Q}/setup-graph?connector=${encodeURIComponent(o)}`);if(!t.ok)throw new Error(`Setup graph fetch failed: ${t.status}`);return t.json()}async function lt(o,t){let e=await fetch(`${Q}/delete-credential?connector=${encodeURIComponent(o)}&field=${encodeURIComponent(t)}`,{method:"POST"});if(!e.ok)throw new Error(`Credential delete failed: ${e.status}`)}async function kt(o){let t=await fetch(`${Q}/clear-credentials?connector=${encodeURIComponent(o)}`,{method:"POST"});if(!t.ok)throw new Error(`Clear credentials failed: ${t.status}`)}async function Z(o,t){let e=await fetch(`${Q}/submit-credentials-for?connector=${encodeURIComponent(o)}`,{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify(t)});if(!e.ok)throw new Error(`Credential submission failed: ${e.status}`);return e.json()}var R=class extends m{constructor(){super(...arguments);this.fields=[];this._submitting=!1}resetSubmitting(){this._submitting=!1}_handleSubmit(e){e.preventDefault();let s=e.target,r=new FormData(s),i={};for(let[n,c]of r.entries())typeof c=="string"&&c.trim()&&(i[n]=c.trim());this._submitting=!0,this.dispatchEvent(new CustomEvent("credential-submit",{bubbles:!0,composed:!0,detail:{values:i}}))}_sourceLabel(e){switch(e){case"config":return"from config";case"environment":return"from environment";default:return""}}render(){let e=this.fields.some(s=>!s.readOnly);return d`
      <form @submit=${this._handleSubmit}>
        ${this.fields.map(s=>d`
          <div class="form-group">
            <label class="${s.required&&!s.readOnly?"required":""}">
              ${s.label}
              ${s.readOnly&&s.source?d`<span class="source-badge">${this._sourceLabel(s.source)}</span>`:""}
            </label>
            ${s.help?d`<div class="help">${s.help}</div>`:""}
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
          ${this._submitting?"Saving...":e?"Save credentials":"Continue"}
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
  `,u([b({attribute:!1})],R.prototype,"fields",2),u([v()],R.prototype,"_submitting",2),R=u([E("setup-credential-form")],R);var I=class extends m{constructor(){super(...arguments);this.candidates=[];this._expandedManual=null}_selectReadyProvider(e,s){this.dispatchEvent(new CustomEvent("provider-ready",{bubbles:!0,composed:!0,detail:{goalName:e,connectorId:s}}))}_selectProvider(e,s){this.dispatchEvent(new CustomEvent("candidate-select",{bubbles:!0,composed:!0,detail:{goalName:e,connectorId:s}}))}_toggleManual(e){this._expandedManual=this._expandedManual===e?null:e}_submitManual(e,s){e.preventDefault();let i=e.target.querySelector("input");i?.value.trim()&&this.dispatchEvent(new CustomEvent("manual-submit",{bubbles:!0,composed:!0,detail:{goalName:s,value:i.value.trim()}}))}render(){return d`${this.candidates.map(e=>d`
      <div class="candidate ${e.available?"candidate--available":"candidate--unavailable"}"
           @click=${e.available?()=>this._toggleManual(e.goalName):l}>
        <div class="candidate-name">${e.description??e.goalName}</div>
        ${!e.available&&e.unmetRequires.length>0?d`
          <div class="unmet">
            <span class="unmet-label">Requires:</span> ${e.unmetRequires.join(", ")}
          </div>
        `:l}
        ${e.available&&this._expandedManual===e.goalName?d`
          <form class="manual-form" @click=${s=>s.stopPropagation()} @submit=${s=>this._submitManual(s,e.goalName)}>
            <input type="text" placeholder="e.g. +447700900001" required />
            <button type="submit">Use this number</button>
          </form>
        `:l}
        ${e.providers.length>0?d`
          <div>
            ${e.providers.map(s=>d`
              <span class="provider-pill ${s.status==="READY"?"provider-pill--ready provider-pill--actionable":""}"
                    @click=${r=>{r.stopPropagation(),s.status==="READY"?this._selectReadyProvider(e.goalName,s.connectorId):this._selectProvider(e.goalName,s.connectorId)}}>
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
  `,u([b({attribute:!1})],I.prototype,"candidates",2),u([v()],I.prototype,"_expandedManual",2),I=u([E("setup-candidate-list")],I);var N=class extends m{constructor(){super(...arguments);this.type="setup";this.message=""}render(){let e=this.type==="ready"?"\u2713":"\u2699";return d`<div class="content"><span class="icon">${e}</span> ${this.message}</div>`}};N.styles=y`
    :host { display: block; padding: 16px; border-radius: 8px; }
    :host([type="ready"]) { background: var(--setup-success-bg, #f0fdf4); color: var(--setup-success, #16a34a); }
    :host([type="setup"]) { background: var(--setup-info-bg, #eff6ff); color: var(--setup-accent, #2563eb); }
    .icon { font-size: 20px; margin-right: 8px; }
    .content { display: flex; align-items: center; font-size: 14px; }
  `,u([b()],N.prototype,"type",2),u([b()],N.prototype,"message",2),N=u([E("setup-status")],N);var g=class extends m{constructor(){super(...arguments);this.connectorId="";this._graph=null;this._activeConnectorId="";this._ancestorStack=[];this._selectedGoalId=null;this._loading=!0;this._error="";this._submitError="";this._submitting=!1}connectedCallback(){super.connectedCallback(),this._loadGraph()}async _loadGraph(){try{this._loading=!0,this._error="",this._graph=await P(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[]}catch(e){this._error=e instanceof Error?e.message:"Failed to load setup status"}finally{this._loading=!1}}_findNode(e){return this._graph?e===this._graph.connectorId?this._graph:this._findInDeps(this._graph.dependencies,e):null}_findInDeps(e,s){for(let r of e){if(r.connectorId===s)return r;let i=this._findInDeps(r.dependencies,s);if(i)return i}return null}_expandTo(e){let s=this._ancestorStack.findIndex(r=>r.connectorId===e);s>=0&&(this._ancestorStack=this._ancestorStack.slice(0,s),this._activeConnectorId=e)}async _drillInto(e){let s=this._findNode(this._activeConnectorId);if(s){if(this._ancestorStack=[...this._ancestorStack,{connectorId:this._activeConnectorId,status:s.status,goals:s.goals,dependencies:s.dependencies}],!this._findNode(e)){let r=await P(e);this._graph&&(this._graph={...this._graph,dependencies:[...this._graph.dependencies,{connectorId:r.connectorId,reason:"provider",status:r.status,goals:r.goals,activeGoal:r.activeGoal,dependencies:r.dependencies}]})}this._activeConnectorId=e}}async _handleCredentialSubmit(e){let{values:s}=e.detail;this._submitError="",this._submitting=!0;try{await Z(this._activeConnectorId,s),this._graph=await P(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[],this._selectedGoalId=null}catch(r){this._submitError=r instanceof Error?r.message:"Failed to save credentials";let i=this.renderRoot.querySelector("setup-credential-form");i&&i.resetSubmitting()}finally{this._submitting=!1}}async _handleManualSubmit(e){let{goalName:s,value:r}=e.detail;this._submitError="",this._submitting=!0;try{await Z(this._activeConnectorId,{number:r}),this._graph=await P(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[],this._selectedGoalId=null}catch(i){this._submitError=i instanceof Error?i.message:"Failed to save"}finally{this._submitting=!1}}async _handleProviderReady(e,s){this._submitError="",this._submitting=!0;try{await Z(this._activeConnectorId,{number:`via:${s}`,provider:s}),this._graph=await P(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[],this._selectedGoalId=null}catch(r){this._submitError=r instanceof Error?r.message:"Failed to select provider"}finally{this._submitting=!1}}_handleProviderReadyEvent(e){let{goalName:s,connectorId:r}=e.detail;this._handleProviderReady(s,r)}_handleCandidateSelect(e){let{connectorId:s}=e.detail;this._drillInto(s)}_statusSummary(e){switch(e){case"READY":return"configured";case"SETUP_REQUIRED":return"needs setup";case"ERROR":return"error";default:return e}}_renderCollapsedRow(e){return d`
      <div class="collapsed-row" @click=${()=>this._expandTo(e.connectorId)}>
        <span class="collapse-icon">▸</span>
        <span class="connector-name">${e.connectorId}</span>
        <span class="connector-summary">— ${this._statusSummary(e.status)}</span>
        <span class="dep-badges">
          ${e.dependencies.map(s=>d`
            <span class="dep-badge ${s.status==="READY"?"dep-badge--ready":"dep-badge--setup"}">
              ${s.connectorId}
            </span>
          `)}
        </span>
      </div>
    `}_handleGoalClick(e){this._selectedGoalId=e,this._submitError=""}_renderGoalSidebar(e){let s=i=>i.status==="satisfied"||i.status==="active",r=this._selectedGoalId;return d`
      <nav class="sidebar" aria-label="Goal steps">
        ${e.map(i=>d`
          <div class="sidebar-step ${s(i)?"sidebar-step--clickable":""} ${r===i.id?"sidebar-step--selected":""}"
               @click=${s(i)?()=>this._handleGoalClick(i.id):l}>
            <span class="dot dot--${i.status}"></span>
            <span class="step-label ${i.status==="pending"||i.status==="blocked"?"step-label--muted":""}">${i.label}</span>
          </div>
        `)}
      </nav>
    `}_renderActiveContent(e){if(!e)return d`<setup-status type="ready" message="All goals satisfied"></setup-status>`;switch(e.type){case"credentials":return d`<setup-credential-form
          .fields=${e.fields??[]}
          @credential-submit=${this._handleCredentialSubmit}
        ></setup-credential-form>`;case"capability":return e.candidates&&e.candidates.length>0?d`<setup-candidate-list
            .candidates=${e.candidates}
            @candidate-select=${this._handleCandidateSelect}
            @manual-submit=${this._handleManualSubmit}
            @provider-ready=${this._handleProviderReadyEvent}
          ></setup-candidate-list>`:d`<div>Waiting for a provider to be configured...</div>`;case"connectivity":{let s=e.connectivity;if(!s)return l;let r=s.status==="connected";return d`
          <div class="connectivity-check">
            <div class="connectivity-icon ${r?"connectivity--ok":"connectivity--error"}">
              ${r?"\u2713":"\u2717"}
            </div>
            <div class="connectivity-message">${s.message}</div>
            ${s.retryable?d`
              <button class="change-btn" @click=${()=>this._loadGraph()}>Retry</button>
            `:""}
          </div>
        `}case"setup":return d`<setup-status type="setup" message="Run the setup playbook to complete configuration"></setup-status>`;case"ready":return d`<setup-status type="ready" message="Connector is ready"></setup-status>`;default:return l}}_renderSatisfiedSummary(e){return d`
      <div class="satisfied-summary">
        <div class="summary-label">${e.label}</div>
        <div class="summary-value">✓ ${e.description||"Configured"}</div>
        <button class="change-btn" @click=${()=>this._handleChangeGoal(e.id)}>Change</button>
      </div>
    `}async _handleChangeGoal(e){let s=this._findNode(this._activeConnectorId);if(!(!s||!s.goals.find(i=>i.id===e))){if(e.startsWith("credentials:"))await kt(this._activeConnectorId);else if(e.startsWith("capability:")){for(let n of s._satisfiedWhenProbes??[])n.field&&await lt(this._activeConnectorId,n.field);let i=e.substring(11);await lt(this._activeConnectorId,i.includes("number")?"number":i)}this._graph=await P(this.connectorId),this._selectedGoalId=null}}_buildContentForGoal(e,s){return s.goals.find(i=>i.id===e)&&e===s.activeGoal?.id?s.activeGoal:null}render(){if(this._loading)return d`<div class="loading">Loading setup status...</div>`;if(this._error)return d`<div class="error">${this._error}</div>`;if(!this._graph)return l;let e=this._findNode(this._activeConnectorId);if(!e)return d`<div class="error">Connector not found in graph</div>`;let s=!!(this._selectedGoalId&&this._selectedGoalId!==e.activeGoal?.id),r=s?this._buildContentForGoal(this._selectedGoalId,e):e.activeGoal,i=s&&!r?e.goals.find(n=>n.id===this._selectedGoalId):null;return d`
      ${this._ancestorStack.map(n=>this._renderCollapsedRow(n))}
      <div class="active-panel">
        <div class="active-header">${this._activeConnectorId}</div>
        ${this._submitError?d`
          <div class="submit-error">
            <span>${this._submitError}</span>
            <button @click=${()=>{this._submitError=""}}>Dismiss</button>
          </div>
        `:l}
        <div class="goal-sidebar">
          ${this._renderGoalSidebar(e.goals)}
          <div class="content">
            ${this._submitting?d`<div class="submit-overlay"><div class="spinner"></div> Saving...</div>`:i?this._renderSatisfiedSummary(i):this._renderActiveContent(r)}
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

    .submit-error { padding: 12px 16px; background: var(--setup-danger-bg, #fef2f2); color: var(--setup-danger, #dc2626); border-radius: 8px; margin-bottom: 12px; font-size: 13px; display: flex; align-items: center; gap: 8px; }
    .submit-error button { background: none; border: 1px solid var(--setup-danger, #dc2626); color: var(--setup-danger, #dc2626); padding: 4px 10px; border-radius: 4px; font-size: 12px; cursor: pointer; font-family: inherit; }

    .submit-overlay { display: flex; align-items: center; gap: 12px; padding: 20px; justify-content: center; color: var(--setup-muted, #666); font-size: 14px; }
    .spinner { width: 20px; height: 20px; border: 2px solid var(--setup-border, #e5e7eb); border-top-color: var(--setup-accent, #2563eb); border-radius: 50%; animation: spin 0.6s linear infinite; }
    @keyframes spin { to { transform: rotate(360deg); } }
  `,u([b({attribute:"connector-id"})],g.prototype,"connectorId",2),u([v()],g.prototype,"_graph",2),u([v()],g.prototype,"_activeConnectorId",2),u([v()],g.prototype,"_ancestorStack",2),u([v()],g.prototype,"_selectedGoalId",2),u([v()],g.prototype,"_loading",2),u([v()],g.prototype,"_error",2),u([v()],g.prototype,"_submitError",2),u([v()],g.prototype,"_submitting",2),g=u([E("setup-dependency-wizard")],g);export{g as SetupDependencyWizard};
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
