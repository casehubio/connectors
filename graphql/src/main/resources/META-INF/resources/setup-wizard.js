var It=Object.defineProperty;var Pt=Object.getOwnPropertyDescriptor;var u=(n,t,e,s)=>{for(var r=s>1?void 0:s?Pt(t,e):t,i=n.length-1,o;i>=0;i--)(o=n[i])&&(r=(s?o(t,e,r):o(r))||r);return s&&r&&It(t,e,r),r};var B=globalThis,F=B.ShadowRoot&&(B.ShadyCSS===void 0||B.ShadyCSS.nativeShadow)&&"adoptedStyleSheets"in Document.prototype&&"replace"in CSSStyleSheet.prototype,X=Symbol(),pt=new WeakMap,O=class{constructor(t,e,s){if(this._$cssResult$=!0,s!==X)throw Error("CSSResult is not constructable. Use `unsafeCSS` or `css` instead.");this.cssText=t,this.t=e}get styleSheet(){let t=this.o,e=this.t;if(F&&t===void 0){let s=e!==void 0&&e.length===1;s&&(t=pt.get(e)),t===void 0&&((this.o=t=new CSSStyleSheet).replaceSync(this.cssText),s&&pt.set(e,t))}return t}toString(){return this.cssText}},ut=n=>new O(typeof n=="string"?n:n+"",void 0,X),y=(n,...t)=>{let e=n.length===1?n[0]:t.reduce((s,r,i)=>s+(o=>{if(o._$cssResult$===!0)return o.cssText;if(typeof o=="number")return o;throw Error("Value passed to 'css' function must be a 'css' function result: "+o+". Use 'unsafeCSS' to pass non-literal values, but take care to ensure page security.")})(r)+n[i+1],n[0]);return new O(e,n,X)},ht=(n,t)=>{if(F)n.adoptedStyleSheets=t.map(e=>e instanceof CSSStyleSheet?e:e.styleSheet);else for(let e of t){let s=document.createElement("style"),r=B.litNonce;r!==void 0&&s.setAttribute("nonce",r),s.textContent=e.cssText,n.appendChild(s)}},W=F?n=>n:n=>n instanceof CSSStyleSheet?(t=>{let e="";for(let s of t.cssRules)e+=s.cssText;return ut(e)})(n):n;var{is:Rt,defineProperty:Nt,getOwnPropertyDescriptor:Mt,getOwnPropertyNames:Ut,getOwnPropertySymbols:Ot,getPrototypeOf:Tt}=Object,V=globalThis,ft=V.trustedTypes,Gt=ft?ft.emptyScript:"",jt=V.reactiveElementPolyfillSupport,T=(n,t)=>n,G={toAttribute(n,t){switch(t){case Boolean:n=n?Gt:null;break;case Object:case Array:n=n==null?n:JSON.stringify(n)}return n},fromAttribute(n,t){let e=n;switch(t){case Boolean:e=n!==null;break;case Number:e=n===null?null:Number(n);break;case Object:case Array:try{e=JSON.parse(n)}catch{e=null}}return e}},K=(n,t)=>!Rt(n,t),mt={attribute:!0,type:String,converter:G,reflect:!1,useDefault:!1,hasChanged:K};Symbol.metadata??=Symbol("metadata"),V.litPropertyMetadata??=new WeakMap;var $=class extends HTMLElement{static addInitializer(t){this._$Ei(),(this.l??=[]).push(t)}static get observedAttributes(){return this.finalize(),this._$Eh&&[...this._$Eh.keys()]}static createProperty(t,e=mt){if(e.state&&(e.attribute=!1),this._$Ei(),this.prototype.hasOwnProperty(t)&&((e=Object.create(e)).wrapped=!0),this.elementProperties.set(t,e),!e.noAccessor){let s=Symbol(),r=this.getPropertyDescriptor(t,s,e);r!==void 0&&Nt(this.prototype,t,r)}}static getPropertyDescriptor(t,e,s){let{get:r,set:i}=Mt(this.prototype,t)??{get(){return this[e]},set(o){this[e]=o}};return{get:r,set(o){let c=r?.call(this);i?.call(this,o),this.requestUpdate(t,c,s)},configurable:!0,enumerable:!0}}static getPropertyOptions(t){return this.elementProperties.get(t)??mt}static _$Ei(){if(this.hasOwnProperty(T("elementProperties")))return;let t=Tt(this);t.finalize(),t.l!==void 0&&(this.l=[...t.l]),this.elementProperties=new Map(t.elementProperties)}static finalize(){if(this.hasOwnProperty(T("finalized")))return;if(this.finalized=!0,this._$Ei(),this.hasOwnProperty(T("properties"))){let e=this.properties,s=[...Ut(e),...Ot(e)];for(let r of s)this.createProperty(r,e[r])}let t=this[Symbol.metadata];if(t!==null){let e=litPropertyMetadata.get(t);if(e!==void 0)for(let[s,r]of e)this.elementProperties.set(s,r)}this._$Eh=new Map;for(let[e,s]of this.elementProperties){let r=this._$Eu(e,s);r!==void 0&&this._$Eh.set(r,e)}this.elementStyles=this.finalizeStyles(this.styles)}static finalizeStyles(t){let e=[];if(Array.isArray(t)){let s=new Set(t.flat(1/0).reverse());for(let r of s)e.unshift(W(r))}else t!==void 0&&e.push(W(t));return e}static _$Eu(t,e){let s=e.attribute;return s===!1?void 0:typeof s=="string"?s:typeof t=="string"?t.toLowerCase():void 0}constructor(){super(),this._$Ep=void 0,this.isUpdatePending=!1,this.hasUpdated=!1,this._$Em=null,this._$Ev()}_$Ev(){this._$ES=new Promise(t=>this.enableUpdating=t),this._$AL=new Map,this._$E_(),this.requestUpdate(),this.constructor.l?.forEach(t=>t(this))}addController(t){(this._$EO??=new Set).add(t),this.renderRoot!==void 0&&this.isConnected&&t.hostConnected?.()}removeController(t){this._$EO?.delete(t)}_$E_(){let t=new Map,e=this.constructor.elementProperties;for(let s of e.keys())this.hasOwnProperty(s)&&(t.set(s,this[s]),delete this[s]);t.size>0&&(this._$Ep=t)}createRenderRoot(){let t=this.shadowRoot??this.attachShadow(this.constructor.shadowRootOptions);return ht(t,this.constructor.elementStyles),t}connectedCallback(){this.renderRoot??=this.createRenderRoot(),this.enableUpdating(!0),this._$EO?.forEach(t=>t.hostConnected?.())}enableUpdating(t){}disconnectedCallback(){this._$EO?.forEach(t=>t.hostDisconnected?.())}attributeChangedCallback(t,e,s){this._$AK(t,s)}_$ET(t,e){let s=this.constructor.elementProperties.get(t),r=this.constructor._$Eu(t,s);if(r!==void 0&&s.reflect===!0){let i=(s.converter?.toAttribute!==void 0?s.converter:G).toAttribute(e,s.type);this._$Em=t,i==null?this.removeAttribute(r):this.setAttribute(r,i),this._$Em=null}}_$AK(t,e){let s=this.constructor,r=s._$Eh.get(t);if(r!==void 0&&this._$Em!==r){let i=s.getPropertyOptions(r),o=typeof i.converter=="function"?{fromAttribute:i.converter}:i.converter?.fromAttribute!==void 0?i.converter:G;this._$Em=r;let c=o.fromAttribute(e,i.type);this[r]=c??this._$Ej?.get(r)??c,this._$Em=null}}requestUpdate(t,e,s,r=!1,i){if(t!==void 0){let o=this.constructor;if(r===!1&&(i=this[t]),s??=o.getPropertyOptions(t),!((s.hasChanged??K)(i,e)||s.useDefault&&s.reflect&&i===this._$Ej?.get(t)&&!this.hasAttribute(o._$Eu(t,s))))return;this.C(t,e,s)}this.isUpdatePending===!1&&(this._$ES=this._$EP())}C(t,e,{useDefault:s,reflect:r,wrapped:i},o){s&&!(this._$Ej??=new Map).has(t)&&(this._$Ej.set(t,o??e??this[t]),i!==!0||o!==void 0)||(this._$AL.has(t)||(this.hasUpdated||s||(e=void 0),this._$AL.set(t,e)),r===!0&&this._$Em!==t&&(this._$Eq??=new Set).add(t))}async _$EP(){this.isUpdatePending=!0;try{await this._$ES}catch(e){Promise.reject(e)}let t=this.scheduleUpdate();return t!=null&&await t,!this.isUpdatePending}scheduleUpdate(){return this.performUpdate()}performUpdate(){if(!this.isUpdatePending)return;if(!this.hasUpdated){if(this.renderRoot??=this.createRenderRoot(),this._$Ep){for(let[r,i]of this._$Ep)this[r]=i;this._$Ep=void 0}let s=this.constructor.elementProperties;if(s.size>0)for(let[r,i]of s){let{wrapped:o}=i,c=this[r];o!==!0||this._$AL.has(r)||c===void 0||this.C(r,void 0,i,c)}}let t=!1,e=this._$AL;try{t=this.shouldUpdate(e),t?(this.willUpdate(e),this._$EO?.forEach(s=>s.hostUpdate?.()),this.update(e)):this._$EM()}catch(s){throw t=!1,this._$EM(),s}t&&this._$AE(e)}willUpdate(t){}_$AE(t){this._$EO?.forEach(e=>e.hostUpdated?.()),this.hasUpdated||(this.hasUpdated=!0,this.firstUpdated(t)),this.updated(t)}_$EM(){this._$AL=new Map,this.isUpdatePending=!1}get updateComplete(){return this.getUpdateComplete()}getUpdateComplete(){return this._$ES}shouldUpdate(t){return!0}update(t){this._$Eq&&=this._$Eq.forEach(e=>this._$ET(e,this[e])),this._$EM()}updated(t){}firstUpdated(t){}};$.elementStyles=[],$.shadowRootOptions={mode:"open"},$[T("elementProperties")]=new Map,$[T("finalized")]=new Map,jt?.({ReactiveElement:$}),(V.reactiveElementVersions??=[]).push("2.1.2");var ot=globalThis,gt=n=>n,Y=ot.trustedTypes,vt=Y?Y.createPolicy("lit-html",{createHTML:n=>n}):void 0,Et="$lit$",E=`lit$${Math.random().toFixed(9).slice(2)}$`,At="?"+E,Ht=`<${At}>`,S=document,H=()=>S.createComment(""),q=n=>n===null||typeof n!="object"&&typeof n!="function",at=Array.isArray,qt=n=>at(n)||typeof n?.[Symbol.iterator]=="function",tt=`[ 	
\f\r]`,j=/<(?:(!--|\/[^a-zA-Z])|(\/?[a-zA-Z][^>\s]*)|(\/?$))/g,bt=/-->/g,_t=/>/g,C=RegExp(`>|${tt}(?:([^\\s"'>=/]+)(${tt}*=${tt}*(?:[^ 	
\f\r"'\`<>=]|("|')|))|$)`,"g"),yt=/'/g,$t=/"/g,Ct=/^(?:script|style|textarea|title)$/i,ct=n=>(t,...e)=>({_$litType$:n,strings:t,values:e}),d=ct(1),Zt=ct(2),Xt=ct(3),k=Symbol.for("lit-noChange"),l=Symbol.for("lit-nothing"),xt=new WeakMap,w=S.createTreeWalker(S,129);function wt(n,t){if(!at(n)||!n.hasOwnProperty("raw"))throw Error("invalid template strings array");return vt!==void 0?vt.createHTML(t):t}var Dt=(n,t)=>{let e=n.length-1,s=[],r,i=t===2?"<svg>":t===3?"<math>":"",o=j;for(let c=0;c<e;c++){let a=n[c],h,f,p=-1,_=0;for(;_<a.length&&(o.lastIndex=_,f=o.exec(a),f!==null);)_=o.lastIndex,o===j?f[1]==="!--"?o=bt:f[1]!==void 0?o=_t:f[2]!==void 0?(Ct.test(f[2])&&(r=RegExp("</"+f[2],"g")),o=C):f[3]!==void 0&&(o=C):o===C?f[0]===">"?(o=r??j,p=-1):f[1]===void 0?p=-2:(p=o.lastIndex-f[2].length,h=f[1],o=f[3]===void 0?C:f[3]==='"'?$t:yt):o===$t||o===yt?o=C:o===bt||o===_t?o=j:(o=C,r=void 0);let x=o===C&&n[c+1].startsWith("/>")?" ":"";i+=o===j?a+Ht:p>=0?(s.push(h),a.slice(0,p)+Et+a.slice(p)+E+x):a+E+(p===-2?c:x)}return[wt(n,i+(n[e]||"<?>")+(t===2?"</svg>":t===3?"</math>":"")),s]},D=class n{constructor({strings:t,_$litType$:e},s){let r;this.parts=[];let i=0,o=0,c=t.length-1,a=this.parts,[h,f]=Dt(t,e);if(this.el=n.createElement(h,s),w.currentNode=this.el.content,e===2||e===3){let p=this.el.content.firstChild;p.replaceWith(...p.childNodes)}for(;(r=w.nextNode())!==null&&a.length<c;){if(r.nodeType===1){if(r.hasAttributes())for(let p of r.getAttributeNames())if(p.endsWith(Et)){let _=f[o++],x=r.getAttribute(p).split(E),L=/([.?@])?(.*)/.exec(_);a.push({type:1,index:i,name:L[2],strings:x,ctor:L[1]==="."?st:L[1]==="?"?rt:L[1]==="@"?it:U}),r.removeAttribute(p)}else p.startsWith(E)&&(a.push({type:6,index:i}),r.removeAttribute(p));if(Ct.test(r.tagName)){let p=r.textContent.split(E),_=p.length-1;if(_>0){r.textContent=Y?Y.emptyScript:"";for(let x=0;x<_;x++)r.append(p[x],H()),w.nextNode(),a.push({type:2,index:++i});r.append(p[_],H())}}}else if(r.nodeType===8)if(r.data===At)a.push({type:2,index:i});else{let p=-1;for(;(p=r.data.indexOf(E,p+1))!==-1;)a.push({type:7,index:i}),p+=E.length-1}i++}}static createElement(t,e){let s=S.createElement("template");return s.innerHTML=t,s}};function M(n,t,e=n,s){if(t===k)return t;let r=s!==void 0?e._$Co?.[s]:e._$Cl,i=q(t)?void 0:t._$litDirective$;return r?.constructor!==i&&(r?._$AO?.(!1),i===void 0?r=void 0:(r=new i(n),r._$AT(n,e,s)),s!==void 0?(e._$Co??=[])[s]=r:e._$Cl=r),r!==void 0&&(t=M(n,r._$AS(n,t.values),r,s)),t}var et=class{constructor(t,e){this._$AV=[],this._$AN=void 0,this._$AD=t,this._$AM=e}get parentNode(){return this._$AM.parentNode}get _$AU(){return this._$AM._$AU}u(t){let{el:{content:e},parts:s}=this._$AD,r=(t?.creationScope??S).importNode(e,!0);w.currentNode=r;let i=w.nextNode(),o=0,c=0,a=s[0];for(;a!==void 0;){if(o===a.index){let h;a.type===2?h=new z(i,i.nextSibling,this,t):a.type===1?h=new a.ctor(i,a.name,a.strings,this,t):a.type===6&&(h=new nt(i,this,t)),this._$AV.push(h),a=s[++c]}o!==a?.index&&(i=w.nextNode(),o++)}return w.currentNode=S,r}p(t){let e=0;for(let s of this._$AV)s!==void 0&&(s.strings!==void 0?(s._$AI(t,s,e),e+=s.strings.length-2):s._$AI(t[e])),e++}},z=class n{get _$AU(){return this._$AM?._$AU??this._$Cv}constructor(t,e,s,r){this.type=2,this._$AH=l,this._$AN=void 0,this._$AA=t,this._$AB=e,this._$AM=s,this.options=r,this._$Cv=r?.isConnected??!0}get parentNode(){let t=this._$AA.parentNode,e=this._$AM;return e!==void 0&&t?.nodeType===11&&(t=e.parentNode),t}get startNode(){return this._$AA}get endNode(){return this._$AB}_$AI(t,e=this){t=M(this,t,e),q(t)?t===l||t==null||t===""?(this._$AH!==l&&this._$AR(),this._$AH=l):t!==this._$AH&&t!==k&&this._(t):t._$litType$!==void 0?this.$(t):t.nodeType!==void 0?this.T(t):qt(t)?this.k(t):this._(t)}O(t){return this._$AA.parentNode.insertBefore(t,this._$AB)}T(t){this._$AH!==t&&(this._$AR(),this._$AH=this.O(t))}_(t){this._$AH!==l&&q(this._$AH)?this._$AA.nextSibling.data=t:this.T(S.createTextNode(t)),this._$AH=t}$(t){let{values:e,_$litType$:s}=t,r=typeof s=="number"?this._$AC(t):(s.el===void 0&&(s.el=D.createElement(wt(s.h,s.h[0]),this.options)),s);if(this._$AH?._$AD===r)this._$AH.p(e);else{let i=new et(r,this),o=i.u(this.options);i.p(e),this.T(o),this._$AH=i}}_$AC(t){let e=xt.get(t.strings);return e===void 0&&xt.set(t.strings,e=new D(t)),e}k(t){at(this._$AH)||(this._$AH=[],this._$AR());let e=this._$AH,s,r=0;for(let i of t)r===e.length?e.push(s=new n(this.O(H()),this.O(H()),this,this.options)):s=e[r],s._$AI(i),r++;r<e.length&&(this._$AR(s&&s._$AB.nextSibling,r),e.length=r)}_$AR(t=this._$AA.nextSibling,e){for(this._$AP?.(!1,!0,e);t!==this._$AB;){let s=gt(t).nextSibling;gt(t).remove(),t=s}}setConnected(t){this._$AM===void 0&&(this._$Cv=t,this._$AP?.(t))}},U=class{get tagName(){return this.element.tagName}get _$AU(){return this._$AM._$AU}constructor(t,e,s,r,i){this.type=1,this._$AH=l,this._$AN=void 0,this.element=t,this.name=e,this._$AM=r,this.options=i,s.length>2||s[0]!==""||s[1]!==""?(this._$AH=Array(s.length-1).fill(new String),this.strings=s):this._$AH=l}_$AI(t,e=this,s,r){let i=this.strings,o=!1;if(i===void 0)t=M(this,t,e,0),o=!q(t)||t!==this._$AH&&t!==k,o&&(this._$AH=t);else{let c=t,a,h;for(t=i[0],a=0;a<i.length-1;a++)h=M(this,c[s+a],e,a),h===k&&(h=this._$AH[a]),o||=!q(h)||h!==this._$AH[a],h===l?t=l:t!==l&&(t+=(h??"")+i[a+1]),this._$AH[a]=h}o&&!r&&this.j(t)}j(t){t===l?this.element.removeAttribute(this.name):this.element.setAttribute(this.name,t??"")}},st=class extends U{constructor(){super(...arguments),this.type=3}j(t){this.element[this.name]=t===l?void 0:t}},rt=class extends U{constructor(){super(...arguments),this.type=4}j(t){this.element.toggleAttribute(this.name,!!t&&t!==l)}},it=class extends U{constructor(t,e,s,r,i){super(t,e,s,r,i),this.type=5}_$AI(t,e=this){if((t=M(this,t,e,0)??l)===k)return;let s=this._$AH,r=t===l&&s!==l||t.capture!==s.capture||t.once!==s.once||t.passive!==s.passive,i=t!==l&&(s===l||r);r&&this.element.removeEventListener(this.name,this,s),i&&this.element.addEventListener(this.name,this,t),this._$AH=t}handleEvent(t){typeof this._$AH=="function"?this._$AH.call(this.options?.host??this.element,t):this._$AH.handleEvent(t)}},nt=class{constructor(t,e,s){this.element=t,this.type=6,this._$AN=void 0,this._$AM=e,this.options=s}get _$AU(){return this._$AM._$AU}_$AI(t){M(this,t)}};var zt=ot.litHtmlPolyfillSupport;zt?.(D,z),(ot.litHtmlVersions??=[]).push("3.3.3");var St=(n,t,e)=>{let s=e?.renderBefore??t,r=s._$litPart$;if(r===void 0){let i=e?.renderBefore??null;s._$litPart$=r=new z(t.insertBefore(H(),i),i,void 0,e??{})}return r._$AI(n),r};var dt=globalThis,m=class extends ${constructor(){super(...arguments),this.renderOptions={host:this},this._$Do=void 0}createRenderRoot(){let t=super.createRenderRoot();return this.renderOptions.renderBefore??=t.firstChild,t}update(t){let e=this.render();this.hasUpdated||(this.renderOptions.isConnected=this.isConnected),super.update(t),this._$Do=St(e,this.renderRoot,this.renderOptions)}connectedCallback(){super.connectedCallback(),this._$Do?.setConnected(!0)}disconnectedCallback(){super.disconnectedCallback(),this._$Do?.setConnected(!1)}render(){return k}};m._$litElement$=!0,m.finalized=!0,dt.litElementHydrateSupport?.({LitElement:m});var Lt=dt.litElementPolyfillSupport;Lt?.({LitElement:m});(dt.litElementVersions??=[]).push("4.2.2");var A=n=>(t,e)=>{e!==void 0?e.addInitializer(()=>{customElements.define(n,t)}):customElements.define(n,t)};var Bt={attribute:!0,type:String,converter:G,reflect:!1,hasChanged:K},Ft=(n=Bt,t,e)=>{let{kind:s,metadata:r}=e,i=globalThis.litPropertyMetadata.get(r);if(i===void 0&&globalThis.litPropertyMetadata.set(r,i=new Map),s==="setter"&&((n=Object.create(n)).wrapped=!0),i.set(e.name,n),s==="accessor"){let{name:o}=e;return{set(c){let a=t.get.call(this);t.set.call(this,c),this.requestUpdate(o,a,n,!0,c)},init(c){return c!==void 0&&this.C(o,void 0,n,c),c}}}if(s==="setter"){let{name:o}=e;return function(c){let a=this[o];t.call(this,c),this.requestUpdate(o,a,n,!0,c)}}throw Error("Unsupported decorator location: "+s)};function b(n){return(t,e)=>typeof e=="object"?Ft(n,t,e):((s,r,i)=>{let o=r.hasOwnProperty(i);return r.constructor.createProperty(i,s),o?Object.getOwnPropertyDescriptor(r,i):void 0})(n,t,e)}function v(n){return b({...n,state:!0,attribute:!1})}var Q="/api/connectors/lifecycle/credential-form";async function I(n){let t=await fetch(`${Q}/setup-graph?connector=${encodeURIComponent(n)}`);if(!t.ok)throw new Error(`Setup graph fetch failed: ${t.status}`);return t.json()}async function lt(n,t){let e=await fetch(`${Q}/delete-credential?connector=${encodeURIComponent(n)}&field=${encodeURIComponent(t)}`,{method:"POST"});if(!e.ok)throw new Error(`Credential delete failed: ${e.status}`);return e.json()}async function kt(n){let t=await fetch(`${Q}/clear-credentials?connector=${encodeURIComponent(n)}`,{method:"POST"});if(!t.ok)throw new Error(`Clear credentials failed: ${t.status}`);return t.json()}async function Z(n,t){let e=await fetch(`${Q}/submit-credentials-for?connector=${encodeURIComponent(n)}`,{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify(t)});if(!e.ok)throw new Error(`Credential submission failed: ${e.status}`);return e.json()}var P=class extends m{constructor(){super(...arguments);this.fields=[];this._submitting=!1}resetSubmitting(){this._submitting=!1}_handleSubmit(e){e.preventDefault();let s=e.target,r=new FormData(s),i={};for(let[o,c]of r.entries())typeof c=="string"&&c.trim()&&(i[o]=c.trim());this._submitting=!0,this.dispatchEvent(new CustomEvent("credential-submit",{bubbles:!0,composed:!0,detail:{values:i}}))}_sourceLabel(e){switch(e){case"config":return"from config";case"environment":return"from environment";default:return""}}render(){let e=this.fields.some(s=>!s.readOnly);return d`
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
    `}};P.styles=y`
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
  `,u([b({attribute:!1})],P.prototype,"fields",2),u([v()],P.prototype,"_submitting",2),P=u([A("setup-credential-form")],P);var R=class extends m{constructor(){super(...arguments);this.candidates=[];this._expandedManual=null}_selectReadyProvider(e,s){this.dispatchEvent(new CustomEvent("provider-ready",{bubbles:!0,composed:!0,detail:{goalName:e,connectorId:s}}))}_selectProvider(e,s){this.dispatchEvent(new CustomEvent("candidate-select",{bubbles:!0,composed:!0,detail:{goalName:e,connectorId:s}}))}_toggleManual(e){this._expandedManual=this._expandedManual===e?null:e}_submitManual(e,s){e.preventDefault();let i=e.target.querySelector("input");i?.value.trim()&&this.dispatchEvent(new CustomEvent("manual-submit",{bubbles:!0,composed:!0,detail:{goalName:s,value:i.value.trim()}}))}render(){return d`${this.candidates.map(e=>d`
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
    `)}`}};R.styles=y`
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
  `,u([b({attribute:!1})],R.prototype,"candidates",2),u([v()],R.prototype,"_expandedManual",2),R=u([A("setup-candidate-list")],R);var N=class extends m{constructor(){super(...arguments);this.type="setup";this.message=""}render(){let e=this.type==="ready"?"\u2713":"\u2699";return d`<div class="content"><span class="icon">${e}</span> ${this.message}</div>`}};N.styles=y`
    :host { display: block; padding: 16px; border-radius: 8px; }
    :host([type="ready"]) { background: var(--setup-success-bg, #f0fdf4); color: var(--setup-success, #16a34a); }
    :host([type="setup"]) { background: var(--setup-info-bg, #eff6ff); color: var(--setup-accent, #2563eb); }
    .icon { font-size: 20px; margin-right: 8px; }
    .content { display: flex; align-items: center; font-size: 14px; }
  `,u([b()],N.prototype,"type",2),u([b()],N.prototype,"message",2),N=u([A("setup-status")],N);var g=class extends m{constructor(){super(...arguments);this.connectorId="";this._graph=null;this._activeConnectorId="";this._ancestorStack=[];this._selectedGoalId=null;this._loading=!0;this._error="";this._submitError="";this._submitting=!1;this._adjacencyMap=new Map}connectedCallback(){super.connectedCallback(),this._loadGraph()}async _loadGraph(){try{this._loading=!0,this._error="",this._graph=await I(this.connectorId),this._adjacencyMap=this._buildAdjacencyMap(this._graph.edges),this._activeConnectorId=this.connectorId,this._ancestorStack=[]}catch(e){this._error=e instanceof Error?e.message:"Failed to load setup status"}finally{this._loading=!1}}_buildAdjacencyMap(e){let s=new Map;for(let r of e??[])s.has(r.from)||s.set(r.from,[]),s.get(r.from).push({to:r.to,impact:r.impact});return s}_classifyCascade(e){let s=[],r="NONE",i=[e],o=new Set;for(;i.length>0;){let c=i.shift();if(!o.has(c)){o.add(c);for(let a of this._adjacencyMap.get(c)??[])s.push({goalId:a.to,impact:a.impact}),a.impact==="DESTRUCTIVE"?r="DESTRUCTIVE":a.impact==="CHECK"&&r!=="DESTRUCTIVE"&&(r="CHECK"),i.push(a.to)}}return{affected:s,worstImpact:r}}_applyCascadeDisplay(e){if(!this._graph)return;let s={NONE:"re-validating",CHECK:"re-checking",DESTRUCTIVE:"invalidated"},r=new Map(e.map(i=>[i.goalId,s[i.impact]??"re-validating"]));this._graph={...this._graph,goals:this._graph.goals.map(i=>r.has(i.id)?{...i,status:r.get(i.id)}:i)}}_reconcile(e){this._graph=e,this._adjacencyMap=this._buildAdjacencyMap(e.edges),this.requestUpdate()}_findNode(e){return this._graph?e===this._graph.connectorId?this._graph:this._findInDeps(this._graph.dependencies,e):null}_findInDeps(e,s){for(let r of e){if(r.connectorId===s)return r;let i=this._findInDeps(r.dependencies,s);if(i)return i}return null}_expandTo(e){let s=this._ancestorStack.findIndex(r=>r.connectorId===e);s>=0&&(this._ancestorStack=this._ancestorStack.slice(0,s),this._activeConnectorId=e)}async _drillInto(e){let s=this._findNode(this._activeConnectorId);if(s){if(this._ancestorStack=[...this._ancestorStack,{connectorId:this._activeConnectorId,status:s.status,goals:s.goals,dependencies:s.dependencies}],!this._findNode(e)){let r=await I(e);this._graph&&(this._graph={...this._graph,dependencies:[...this._graph.dependencies,{connectorId:r.connectorId,reason:"provider",status:r.status,goals:r.goals,activeGoal:r.activeGoal,dependencies:r.dependencies}]})}this._activeConnectorId=e}}async _handleCredentialSubmit(e){let{values:s}=e.detail;this._submitError="";let r=this._graph?.activeGoal?.id;if(r&&this._adjacencyMap.size>0){let{affected:i,worstImpact:o}=this._classifyCascade(r);i.length>0&&this._applyCascadeDisplay(i),o!=="NONE"&&(this._submitting=!0)}else this._submitting=!0;try{let i=await Z(this._activeConnectorId,s);this._reconcile(i),this._activeConnectorId=this.connectorId,this._ancestorStack=[],this._selectedGoalId=null}catch(i){this._submitError=i instanceof Error?i.message:"Failed to save credentials";let o=this.renderRoot.querySelector("setup-credential-form");o&&o.resetSubmitting(),this._graph=await I(this.connectorId),this._adjacencyMap=this._buildAdjacencyMap(this._graph.edges)}finally{this._submitting=!1}}async _handleManualSubmit(e){let{goalName:s,value:r}=e.detail;this._submitError="",this._submitting=!0;try{await Z(this._activeConnectorId,{number:r}),this._graph=await I(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[],this._selectedGoalId=null}catch(i){this._submitError=i instanceof Error?i.message:"Failed to save"}finally{this._submitting=!1}}async _handleProviderReady(e,s){this._submitError="",this._submitting=!0;try{await Z(this._activeConnectorId,{number:`via:${s}`,provider:s}),this._graph=await I(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[],this._selectedGoalId=null}catch(r){this._submitError=r instanceof Error?r.message:"Failed to select provider"}finally{this._submitting=!1}}_handleProviderReadyEvent(e){let{goalName:s,connectorId:r}=e.detail;this._handleProviderReady(s,r)}_handleCandidateSelect(e){let{connectorId:s}=e.detail;this._drillInto(s)}_statusSummary(e){switch(e){case"READY":return"configured";case"SETUP_REQUIRED":return"needs setup";case"ERROR":return"error";default:return e}}_renderCollapsedRow(e){return d`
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
    `}async _handleChangeGoal(e){let s=this._findNode(this._activeConnectorId);if(!s||!s.goals.find(c=>c.id===e))return;let{affected:i}=this._classifyCascade(e);i.length>0&&this._applyCascadeDisplay(i);let o=null;if(e.startsWith("credentials:"))o=await kt(this._activeConnectorId);else if(e.startsWith("capability:")){for(let a of s._satisfiedWhenProbes??[])a.field&&(o=await lt(this._activeConnectorId,a.field));let c=e.substring(11);o=await lt(this._activeConnectorId,c.includes("number")?"number":c)}o?this._reconcile(o):(this._graph=await I(this.connectorId),this._adjacencyMap=this._buildAdjacencyMap(this._graph.edges)),this._selectedGoalId=null}_buildContentForGoal(e,s){return s.goals.find(i=>i.id===e)&&e===s.activeGoal?.id?s.activeGoal:null}render(){if(this._loading)return d`<div class="loading">Loading setup status...</div>`;if(this._error)return d`<div class="error">${this._error}</div>`;if(!this._graph)return l;let e=this._findNode(this._activeConnectorId);if(!e)return d`<div class="error">Connector not found in graph</div>`;let s=!!(this._selectedGoalId&&this._selectedGoalId!==e.activeGoal?.id),r=s?this._buildContentForGoal(this._selectedGoalId,e):e.activeGoal,i=s&&!r?e.goals.find(o=>o.id===this._selectedGoalId):null;return d`
      ${this._ancestorStack.map(o=>this._renderCollapsedRow(o))}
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
    .dot--re-validating { background: #9ca3af; animation: pulse 1.2s ease-in-out infinite; }
    .dot--re-checking { background: #f59e0b; animation: pulse 1.2s ease-in-out infinite; }
    .dot--invalidated { background: #dc2626; animation: pulse 0.8s ease-in-out infinite; }
    @keyframes pulse { 0%, 100% { opacity: 1; } 50% { opacity: 0.4; } }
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
  `,u([b({attribute:"connector-id"})],g.prototype,"connectorId",2),u([v()],g.prototype,"_graph",2),u([v()],g.prototype,"_activeConnectorId",2),u([v()],g.prototype,"_ancestorStack",2),u([v()],g.prototype,"_selectedGoalId",2),u([v()],g.prototype,"_loading",2),u([v()],g.prototype,"_error",2),u([v()],g.prototype,"_submitError",2),u([v()],g.prototype,"_submitting",2),g=u([A("setup-dependency-wizard")],g);export{g as SetupDependencyWizard};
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
