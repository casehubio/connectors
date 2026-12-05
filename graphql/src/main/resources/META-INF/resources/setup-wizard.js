var kt=Object.defineProperty;var Pt=Object.getOwnPropertyDescriptor;var h=(i,t,e,s)=>{for(var r=s>1?void 0:s?Pt(t,e):t,o=i.length-1,n;o>=0;o--)(n=i[o])&&(r=(s?n(t,e,r):n(r))||r);return s&&r&&kt(t,e,r),r};var B=globalThis,F=B.ShadowRoot&&(B.ShadyCSS===void 0||B.ShadyCSS.nativeShadow)&&"adoptedStyleSheets"in Document.prototype&&"replace"in CSSStyleSheet.prototype,W=Symbol(),pt=new WeakMap,O=class{constructor(t,e,s){if(this._$cssResult$=!0,s!==W)throw Error("CSSResult is not constructable. Use `unsafeCSS` or `css` instead.");this.cssText=t,this.t=e}get styleSheet(){let t=this.o,e=this.t;if(F&&t===void 0){let s=e!==void 0&&e.length===1;s&&(t=pt.get(e)),t===void 0&&((this.o=t=new CSSStyleSheet).replaceSync(this.cssText),s&&pt.set(e,t))}return t}toString(){return this.cssText}},ht=i=>new O(typeof i=="string"?i:i+"",void 0,W),$=(i,...t)=>{let e=i.length===1?i[0]:t.reduce((s,r,o)=>s+(n=>{if(n._$cssResult$===!0)return n.cssText;if(typeof n=="number")return n;throw Error("Value passed to 'css' function must be a 'css' function result: "+n+". Use 'unsafeCSS' to pass non-literal values, but take care to ensure page security.")})(r)+i[o+1],i[0]);return new O(e,i,W)},ut=(i,t)=>{if(F)i.adoptedStyleSheets=t.map(e=>e instanceof CSSStyleSheet?e:e.styleSheet);else for(let e of t){let s=document.createElement("style"),r=B.litNonce;r!==void 0&&s.setAttribute("nonce",r),s.textContent=e.cssText,i.appendChild(s)}},Z=F?i=>i:i=>i instanceof CSSStyleSheet?(t=>{let e="";for(let s of t.cssRules)e+=s.cssText;return ht(e)})(i):i;var{is:Rt,defineProperty:It,getOwnPropertyDescriptor:Nt,getOwnPropertyNames:Ut,getOwnPropertySymbols:Mt,getPrototypeOf:Ot}=Object,V=globalThis,mt=V.trustedTypes,Gt=mt?mt.emptyScript:"",Tt=V.reactiveElementPolyfillSupport,G=(i,t)=>i,T={toAttribute(i,t){switch(t){case Boolean:i=i?Gt:null;break;case Object:case Array:i=i==null?i:JSON.stringify(i)}return i},fromAttribute(i,t){let e=i;switch(t){case Boolean:e=i!==null;break;case Number:e=i===null?null:Number(i);break;case Object:case Array:try{e=JSON.parse(i)}catch{e=null}}return e}},Y=(i,t)=>!Rt(i,t),ft={attribute:!0,type:String,converter:T,reflect:!1,useDefault:!1,hasChanged:Y};Symbol.metadata??=Symbol("metadata"),V.litPropertyMetadata??=new WeakMap;var y=class extends HTMLElement{static addInitializer(t){this._$Ei(),(this.l??=[]).push(t)}static get observedAttributes(){return this.finalize(),this._$Eh&&[...this._$Eh.keys()]}static createProperty(t,e=ft){if(e.state&&(e.attribute=!1),this._$Ei(),this.prototype.hasOwnProperty(t)&&((e=Object.create(e)).wrapped=!0),this.elementProperties.set(t,e),!e.noAccessor){let s=Symbol(),r=this.getPropertyDescriptor(t,s,e);r!==void 0&&It(this.prototype,t,r)}}static getPropertyDescriptor(t,e,s){let{get:r,set:o}=Nt(this.prototype,t)??{get(){return this[e]},set(n){this[e]=n}};return{get:r,set(n){let d=r?.call(this);o?.call(this,n),this.requestUpdate(t,d,s)},configurable:!0,enumerable:!0}}static getPropertyOptions(t){return this.elementProperties.get(t)??ft}static _$Ei(){if(this.hasOwnProperty(G("elementProperties")))return;let t=Ot(this);t.finalize(),t.l!==void 0&&(this.l=[...t.l]),this.elementProperties=new Map(t.elementProperties)}static finalize(){if(this.hasOwnProperty(G("finalized")))return;if(this.finalized=!0,this._$Ei(),this.hasOwnProperty(G("properties"))){let e=this.properties,s=[...Ut(e),...Mt(e)];for(let r of s)this.createProperty(r,e[r])}let t=this[Symbol.metadata];if(t!==null){let e=litPropertyMetadata.get(t);if(e!==void 0)for(let[s,r]of e)this.elementProperties.set(s,r)}this._$Eh=new Map;for(let[e,s]of this.elementProperties){let r=this._$Eu(e,s);r!==void 0&&this._$Eh.set(r,e)}this.elementStyles=this.finalizeStyles(this.styles)}static finalizeStyles(t){let e=[];if(Array.isArray(t)){let s=new Set(t.flat(1/0).reverse());for(let r of s)e.unshift(Z(r))}else t!==void 0&&e.push(Z(t));return e}static _$Eu(t,e){let s=e.attribute;return s===!1?void 0:typeof s=="string"?s:typeof t=="string"?t.toLowerCase():void 0}constructor(){super(),this._$Ep=void 0,this.isUpdatePending=!1,this.hasUpdated=!1,this._$Em=null,this._$Ev()}_$Ev(){this._$ES=new Promise(t=>this.enableUpdating=t),this._$AL=new Map,this._$E_(),this.requestUpdate(),this.constructor.l?.forEach(t=>t(this))}addController(t){(this._$EO??=new Set).add(t),this.renderRoot!==void 0&&this.isConnected&&t.hostConnected?.()}removeController(t){this._$EO?.delete(t)}_$E_(){let t=new Map,e=this.constructor.elementProperties;for(let s of e.keys())this.hasOwnProperty(s)&&(t.set(s,this[s]),delete this[s]);t.size>0&&(this._$Ep=t)}createRenderRoot(){let t=this.shadowRoot??this.attachShadow(this.constructor.shadowRootOptions);return ut(t,this.constructor.elementStyles),t}connectedCallback(){this.renderRoot??=this.createRenderRoot(),this.enableUpdating(!0),this._$EO?.forEach(t=>t.hostConnected?.())}enableUpdating(t){}disconnectedCallback(){this._$EO?.forEach(t=>t.hostDisconnected?.())}attributeChangedCallback(t,e,s){this._$AK(t,s)}_$ET(t,e){let s=this.constructor.elementProperties.get(t),r=this.constructor._$Eu(t,s);if(r!==void 0&&s.reflect===!0){let o=(s.converter?.toAttribute!==void 0?s.converter:T).toAttribute(e,s.type);this._$Em=t,o==null?this.removeAttribute(r):this.setAttribute(r,o),this._$Em=null}}_$AK(t,e){let s=this.constructor,r=s._$Eh.get(t);if(r!==void 0&&this._$Em!==r){let o=s.getPropertyOptions(r),n=typeof o.converter=="function"?{fromAttribute:o.converter}:o.converter?.fromAttribute!==void 0?o.converter:T;this._$Em=r;let d=n.fromAttribute(e,o.type);this[r]=d??this._$Ej?.get(r)??d,this._$Em=null}}requestUpdate(t,e,s,r=!1,o){if(t!==void 0){let n=this.constructor;if(r===!1&&(o=this[t]),s??=n.getPropertyOptions(t),!((s.hasChanged??Y)(o,e)||s.useDefault&&s.reflect&&o===this._$Ej?.get(t)&&!this.hasAttribute(n._$Eu(t,s))))return;this.C(t,e,s)}this.isUpdatePending===!1&&(this._$ES=this._$EP())}C(t,e,{useDefault:s,reflect:r,wrapped:o},n){s&&!(this._$Ej??=new Map).has(t)&&(this._$Ej.set(t,n??e??this[t]),o!==!0||n!==void 0)||(this._$AL.has(t)||(this.hasUpdated||s||(e=void 0),this._$AL.set(t,e)),r===!0&&this._$Em!==t&&(this._$Eq??=new Set).add(t))}async _$EP(){this.isUpdatePending=!0;try{await this._$ES}catch(e){Promise.reject(e)}let t=this.scheduleUpdate();return t!=null&&await t,!this.isUpdatePending}scheduleUpdate(){return this.performUpdate()}performUpdate(){if(!this.isUpdatePending)return;if(!this.hasUpdated){if(this.renderRoot??=this.createRenderRoot(),this._$Ep){for(let[r,o]of this._$Ep)this[r]=o;this._$Ep=void 0}let s=this.constructor.elementProperties;if(s.size>0)for(let[r,o]of s){let{wrapped:n}=o,d=this[r];n!==!0||this._$AL.has(r)||d===void 0||this.C(r,void 0,o,d)}}let t=!1,e=this._$AL;try{t=this.shouldUpdate(e),t?(this.willUpdate(e),this._$EO?.forEach(s=>s.hostUpdate?.()),this.update(e)):this._$EM()}catch(s){throw t=!1,this._$EM(),s}t&&this._$AE(e)}willUpdate(t){}_$AE(t){this._$EO?.forEach(e=>e.hostUpdated?.()),this.hasUpdated||(this.hasUpdated=!0,this.firstUpdated(t)),this.updated(t)}_$EM(){this._$AL=new Map,this.isUpdatePending=!1}get updateComplete(){return this.getUpdateComplete()}getUpdateComplete(){return this._$ES}shouldUpdate(t){return!0}update(t){this._$Eq&&=this._$Eq.forEach(e=>this._$ET(e,this[e])),this._$EM()}updated(t){}firstUpdated(t){}};y.elementStyles=[],y.shadowRootOptions={mode:"open"},y[G("elementProperties")]=new Map,y[G("finalized")]=new Map,Tt?.({ReactiveElement:y}),(V.reactiveElementVersions??=[]).push("2.1.2");var ot=globalThis,vt=i=>i,K=ot.trustedTypes,gt=K?K.createPolicy("lit-html",{createHTML:i=>i}):void 0,At="$lit$",A=`lit$${Math.random().toFixed(9).slice(2)}$`,Et="?"+A,Ht=`<${Et}>`,w=document,j=()=>w.createComment(""),q=i=>i===null||typeof i!="object"&&typeof i!="function",nt=Array.isArray,jt=i=>nt(i)||typeof i?.[Symbol.iterator]=="function",X=`[ 	
\f\r]`,H=/<(?:(!--|\/[^a-zA-Z])|(\/?[a-zA-Z][^>\s]*)|(\/?$))/g,bt=/-->/g,_t=/>/g,C=RegExp(`>|${X}(?:([^\\s"'>=/]+)(${X}*=${X}*(?:[^ 	
\f\r"'\`<>=]|("|')|))|$)`,"g"),$t=/'/g,yt=/"/g,Ct=/^(?:script|style|textarea|title)$/i,at=i=>(t,...e)=>({_$litType$:i,strings:t,values:e}),l=at(1),Qt=at(2),Wt=at(3),k=Symbol.for("lit-noChange"),c=Symbol.for("lit-nothing"),xt=new WeakMap,S=w.createTreeWalker(w,129);function St(i,t){if(!nt(i)||!i.hasOwnProperty("raw"))throw Error("invalid template strings array");return gt!==void 0?gt.createHTML(t):t}var qt=(i,t)=>{let e=i.length-1,s=[],r,o=t===2?"<svg>":t===3?"<math>":"",n=H;for(let d=0;d<e;d++){let a=i[d],u,m,p=-1,_=0;for(;_<a.length&&(n.lastIndex=_,m=n.exec(a),m!==null);)_=n.lastIndex,n===H?m[1]==="!--"?n=bt:m[1]!==void 0?n=_t:m[2]!==void 0?(Ct.test(m[2])&&(r=RegExp("</"+m[2],"g")),n=C):m[3]!==void 0&&(n=C):n===C?m[0]===">"?(n=r??H,p=-1):m[1]===void 0?p=-2:(p=n.lastIndex-m[2].length,u=m[1],n=m[3]===void 0?C:m[3]==='"'?yt:$t):n===yt||n===$t?n=C:n===bt||n===_t?n=H:(n=C,r=void 0);let x=n===C&&i[d+1].startsWith("/>")?" ":"";o+=n===H?a+Ht:p>=0?(s.push(u),a.slice(0,p)+At+a.slice(p)+A+x):a+A+(p===-2?d:x)}return[St(i,o+(i[e]||"<?>")+(t===2?"</svg>":t===3?"</math>":"")),s]},D=class i{constructor({strings:t,_$litType$:e},s){let r;this.parts=[];let o=0,n=0,d=t.length-1,a=this.parts,[u,m]=qt(t,e);if(this.el=i.createElement(u,s),S.currentNode=this.el.content,e===2||e===3){let p=this.el.content.firstChild;p.replaceWith(...p.childNodes)}for(;(r=S.nextNode())!==null&&a.length<d;){if(r.nodeType===1){if(r.hasAttributes())for(let p of r.getAttributeNames())if(p.endsWith(At)){let _=m[n++],x=r.getAttribute(p).split(A),L=/([.?@])?(.*)/.exec(_);a.push({type:1,index:o,name:L[2],strings:x,ctor:L[1]==="."?et:L[1]==="?"?st:L[1]==="@"?rt:U}),r.removeAttribute(p)}else p.startsWith(A)&&(a.push({type:6,index:o}),r.removeAttribute(p));if(Ct.test(r.tagName)){let p=r.textContent.split(A),_=p.length-1;if(_>0){r.textContent=K?K.emptyScript:"";for(let x=0;x<_;x++)r.append(p[x],j()),S.nextNode(),a.push({type:2,index:++o});r.append(p[_],j())}}}else if(r.nodeType===8)if(r.data===Et)a.push({type:2,index:o});else{let p=-1;for(;(p=r.data.indexOf(A,p+1))!==-1;)a.push({type:7,index:o}),p+=A.length-1}o++}}static createElement(t,e){let s=w.createElement("template");return s.innerHTML=t,s}};function N(i,t,e=i,s){if(t===k)return t;let r=s!==void 0?e._$Co?.[s]:e._$Cl,o=q(t)?void 0:t._$litDirective$;return r?.constructor!==o&&(r?._$AO?.(!1),o===void 0?r=void 0:(r=new o(i),r._$AT(i,e,s)),s!==void 0?(e._$Co??=[])[s]=r:e._$Cl=r),r!==void 0&&(t=N(i,r._$AS(i,t.values),r,s)),t}var tt=class{constructor(t,e){this._$AV=[],this._$AN=void 0,this._$AD=t,this._$AM=e}get parentNode(){return this._$AM.parentNode}get _$AU(){return this._$AM._$AU}u(t){let{el:{content:e},parts:s}=this._$AD,r=(t?.creationScope??w).importNode(e,!0);S.currentNode=r;let o=S.nextNode(),n=0,d=0,a=s[0];for(;a!==void 0;){if(n===a.index){let u;a.type===2?u=new z(o,o.nextSibling,this,t):a.type===1?u=new a.ctor(o,a.name,a.strings,this,t):a.type===6&&(u=new it(o,this,t)),this._$AV.push(u),a=s[++d]}n!==a?.index&&(o=S.nextNode(),n++)}return S.currentNode=w,r}p(t){let e=0;for(let s of this._$AV)s!==void 0&&(s.strings!==void 0?(s._$AI(t,s,e),e+=s.strings.length-2):s._$AI(t[e])),e++}},z=class i{get _$AU(){return this._$AM?._$AU??this._$Cv}constructor(t,e,s,r){this.type=2,this._$AH=c,this._$AN=void 0,this._$AA=t,this._$AB=e,this._$AM=s,this.options=r,this._$Cv=r?.isConnected??!0}get parentNode(){let t=this._$AA.parentNode,e=this._$AM;return e!==void 0&&t?.nodeType===11&&(t=e.parentNode),t}get startNode(){return this._$AA}get endNode(){return this._$AB}_$AI(t,e=this){t=N(this,t,e),q(t)?t===c||t==null||t===""?(this._$AH!==c&&this._$AR(),this._$AH=c):t!==this._$AH&&t!==k&&this._(t):t._$litType$!==void 0?this.$(t):t.nodeType!==void 0?this.T(t):jt(t)?this.k(t):this._(t)}O(t){return this._$AA.parentNode.insertBefore(t,this._$AB)}T(t){this._$AH!==t&&(this._$AR(),this._$AH=this.O(t))}_(t){this._$AH!==c&&q(this._$AH)?this._$AA.nextSibling.data=t:this.T(w.createTextNode(t)),this._$AH=t}$(t){let{values:e,_$litType$:s}=t,r=typeof s=="number"?this._$AC(t):(s.el===void 0&&(s.el=D.createElement(St(s.h,s.h[0]),this.options)),s);if(this._$AH?._$AD===r)this._$AH.p(e);else{let o=new tt(r,this),n=o.u(this.options);o.p(e),this.T(n),this._$AH=o}}_$AC(t){let e=xt.get(t.strings);return e===void 0&&xt.set(t.strings,e=new D(t)),e}k(t){nt(this._$AH)||(this._$AH=[],this._$AR());let e=this._$AH,s,r=0;for(let o of t)r===e.length?e.push(s=new i(this.O(j()),this.O(j()),this,this.options)):s=e[r],s._$AI(o),r++;r<e.length&&(this._$AR(s&&s._$AB.nextSibling,r),e.length=r)}_$AR(t=this._$AA.nextSibling,e){for(this._$AP?.(!1,!0,e);t!==this._$AB;){let s=vt(t).nextSibling;vt(t).remove(),t=s}}setConnected(t){this._$AM===void 0&&(this._$Cv=t,this._$AP?.(t))}},U=class{get tagName(){return this.element.tagName}get _$AU(){return this._$AM._$AU}constructor(t,e,s,r,o){this.type=1,this._$AH=c,this._$AN=void 0,this.element=t,this.name=e,this._$AM=r,this.options=o,s.length>2||s[0]!==""||s[1]!==""?(this._$AH=Array(s.length-1).fill(new String),this.strings=s):this._$AH=c}_$AI(t,e=this,s,r){let o=this.strings,n=!1;if(o===void 0)t=N(this,t,e,0),n=!q(t)||t!==this._$AH&&t!==k,n&&(this._$AH=t);else{let d=t,a,u;for(t=o[0],a=0;a<o.length-1;a++)u=N(this,d[s+a],e,a),u===k&&(u=this._$AH[a]),n||=!q(u)||u!==this._$AH[a],u===c?t=c:t!==c&&(t+=(u??"")+o[a+1]),this._$AH[a]=u}n&&!r&&this.j(t)}j(t){t===c?this.element.removeAttribute(this.name):this.element.setAttribute(this.name,t??"")}},et=class extends U{constructor(){super(...arguments),this.type=3}j(t){this.element[this.name]=t===c?void 0:t}},st=class extends U{constructor(){super(...arguments),this.type=4}j(t){this.element.toggleAttribute(this.name,!!t&&t!==c)}},rt=class extends U{constructor(t,e,s,r,o){super(t,e,s,r,o),this.type=5}_$AI(t,e=this){if((t=N(this,t,e,0)??c)===k)return;let s=this._$AH,r=t===c&&s!==c||t.capture!==s.capture||t.once!==s.once||t.passive!==s.passive,o=t!==c&&(s===c||r);r&&this.element.removeEventListener(this.name,this,s),o&&this.element.addEventListener(this.name,this,t),this._$AH=t}handleEvent(t){typeof this._$AH=="function"?this._$AH.call(this.options?.host??this.element,t):this._$AH.handleEvent(t)}},it=class{constructor(t,e,s){this.element=t,this.type=6,this._$AN=void 0,this._$AM=e,this.options=s}get _$AU(){return this._$AM._$AU}_$AI(t){N(this,t)}};var Dt=ot.litHtmlPolyfillSupport;Dt?.(D,z),(ot.litHtmlVersions??=[]).push("3.3.3");var wt=(i,t,e)=>{let s=e?.renderBefore??t,r=s._$litPart$;if(r===void 0){let o=e?.renderBefore??null;s._$litPart$=r=new z(t.insertBefore(j(),o),o,void 0,e??{})}return r._$AI(i),r};var dt=globalThis,f=class extends y{constructor(){super(...arguments),this.renderOptions={host:this},this._$Do=void 0}createRenderRoot(){let t=super.createRenderRoot();return this.renderOptions.renderBefore??=t.firstChild,t}update(t){let e=this.render();this.hasUpdated||(this.renderOptions.isConnected=this.isConnected),super.update(t),this._$Do=wt(e,this.renderRoot,this.renderOptions)}connectedCallback(){super.connectedCallback(),this._$Do?.setConnected(!0)}disconnectedCallback(){super.disconnectedCallback(),this._$Do?.setConnected(!1)}render(){return k}};f._$litElement$=!0,f.finalized=!0,dt.litElementHydrateSupport?.({LitElement:f});var zt=dt.litElementPolyfillSupport;zt?.({LitElement:f});(dt.litElementVersions??=[]).push("4.2.2");var E=i=>(t,e)=>{e!==void 0?e.addInitializer(()=>{customElements.define(i,t)}):customElements.define(i,t)};var Lt={attribute:!0,type:String,converter:T,reflect:!1,hasChanged:Y},Bt=(i=Lt,t,e)=>{let{kind:s,metadata:r}=e,o=globalThis.litPropertyMetadata.get(r);if(o===void 0&&globalThis.litPropertyMetadata.set(r,o=new Map),s==="setter"&&((i=Object.create(i)).wrapped=!0),o.set(e.name,i),s==="accessor"){let{name:n}=e;return{set(d){let a=t.get.call(this);t.set.call(this,d),this.requestUpdate(n,a,i,!0,d)},init(d){return d!==void 0&&this.C(n,void 0,i,d),d}}}if(s==="setter"){let{name:n}=e;return function(d){let a=this[n];t.call(this,d),this.requestUpdate(n,a,i,!0,d)}}throw Error("Unsupported decorator location: "+s)};function g(i){return(t,e)=>typeof e=="object"?Bt(i,t,e):((s,r,o)=>{let n=r.hasOwnProperty(o);return r.constructor.createProperty(o,s),n?Object.getOwnPropertyDescriptor(r,o):void 0})(i,t,e)}function b(i){return g({...i,state:!0,attribute:!1})}var lt="/api/connectors/lifecycle/credential-form";async function M(i){let t=await fetch(`${lt}/setup-graph?connector=${encodeURIComponent(i)}`);if(!t.ok)throw new Error(`Setup graph fetch failed: ${t.status}`);return t.json()}async function ct(i,t){let e=await fetch(`${lt}/delete-credential?connector=${encodeURIComponent(i)}&field=${encodeURIComponent(t)}`,{method:"POST"});if(!e.ok)throw new Error(`Credential delete failed: ${e.status}`)}async function Q(i,t){let e=await fetch(`${lt}/submit-credentials-for?connector=${encodeURIComponent(i)}`,{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify(t)});if(!e.ok)throw new Error(`Credential submission failed: ${e.status}`);return e.json()}var P=class extends f{constructor(){super(...arguments);this.fields=[];this._submitting=!1}resetSubmitting(){this._submitting=!1}_handleSubmit(e){e.preventDefault();let s=e.target,r=new FormData(s),o={};for(let[n,d]of r.entries())typeof d=="string"&&d.trim()&&(o[n]=d.trim());this._submitting=!0,this.dispatchEvent(new CustomEvent("credential-submit",{bubbles:!0,composed:!0,detail:{values:o}}))}render(){return l`
      <form @submit=${this._handleSubmit}>
        ${this.fields.map(e=>l`
          <div class="form-group">
            <label class="${e.required?"required":""}">${e.label}</label>
            ${e.help?l`<div class="help">${e.help}</div>`:""}
            <input
              name=${e.name}
              type=${e.type==="password"?"password":"text"}
              ?required=${e.required}
              placeholder=${e.placeholder??""}
              .value=${e.value??""}
            />
          </div>
        `)}
        <button type="submit" ?disabled=${this._submitting}>
          ${this._submitting?"Saving...":"Save credentials"}
        </button>
      </form>
    `}};P.styles=$`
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
    .required::after { content: ' *'; color: var(--setup-danger, #dc2626); }
    button {
      padding: 10px 20px; background: var(--setup-accent, #2563eb); color: #fff;
      border: none; border-radius: 6px; font-size: 14px; cursor: pointer; font-family: inherit;
    }
    button:hover { opacity: 0.9; }
    button:disabled { opacity: 0.5; cursor: not-allowed; }
  `,h([g({attribute:!1})],P.prototype,"fields",2),h([b()],P.prototype,"_submitting",2),P=h([E("setup-credential-form")],P);var R=class extends f{constructor(){super(...arguments);this.candidates=[];this._expandedManual=null}_selectReadyProvider(e,s){this.dispatchEvent(new CustomEvent("provider-ready",{bubbles:!0,composed:!0,detail:{goalName:e,connectorId:s}}))}_selectProvider(e,s){this.dispatchEvent(new CustomEvent("candidate-select",{bubbles:!0,composed:!0,detail:{goalName:e,connectorId:s}}))}_toggleManual(e){this._expandedManual=this._expandedManual===e?null:e}_submitManual(e,s){e.preventDefault();let o=e.target.querySelector("input");o?.value.trim()&&this.dispatchEvent(new CustomEvent("manual-submit",{bubbles:!0,composed:!0,detail:{goalName:s,value:o.value.trim()}}))}render(){return l`${this.candidates.map(e=>l`
      <div class="candidate ${e.available?"candidate--available":"candidate--unavailable"}"
           @click=${e.available?()=>this._toggleManual(e.goalName):c}>
        <div class="candidate-name">${e.description??e.goalName}</div>
        ${!e.available&&e.unmetRequires.length>0?l`
          <div class="unmet">
            <span class="unmet-label">Requires:</span> ${e.unmetRequires.join(", ")}
          </div>
        `:c}
        ${e.available&&this._expandedManual===e.goalName?l`
          <form class="manual-form" @click=${s=>s.stopPropagation()} @submit=${s=>this._submitManual(s,e.goalName)}>
            <input type="text" placeholder="e.g. +447700900001" required />
            <button type="submit">Use this number</button>
          </form>
        `:c}
        ${e.providers.length>0?l`
          <div>
            ${e.providers.map(s=>l`
              <span class="provider-pill ${s.status==="READY"?"provider-pill--ready provider-pill--actionable":""}"
                    @click=${r=>{r.stopPropagation(),s.status==="READY"?this._selectReadyProvider(e.goalName,s.connectorId):this._selectProvider(e.goalName,s.connectorId)}}>
                ${s.status==="READY"?"\u2713 ":""}${s.label??s.connectorId}${s.status==="READY"?" \u2014 Use":""}
              </span>
            `)}
          </div>
        `:c}
      </div>
    `)}`}};R.styles=$`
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
  `,h([g({attribute:!1})],R.prototype,"candidates",2),h([b()],R.prototype,"_expandedManual",2),R=h([E("setup-candidate-list")],R);var I=class extends f{constructor(){super(...arguments);this.type="setup";this.message=""}render(){let e=this.type==="ready"?"\u2713":"\u2699";return l`<div class="content"><span class="icon">${e}</span> ${this.message}</div>`}};I.styles=$`
    :host { display: block; padding: 16px; border-radius: 8px; }
    :host([type="ready"]) { background: var(--setup-success-bg, #f0fdf4); color: var(--setup-success, #16a34a); }
    :host([type="setup"]) { background: var(--setup-info-bg, #eff6ff); color: var(--setup-accent, #2563eb); }
    .icon { font-size: 20px; margin-right: 8px; }
    .content { display: flex; align-items: center; font-size: 14px; }
  `,h([g()],I.prototype,"type",2),h([g()],I.prototype,"message",2),I=h([E("setup-status")],I);var v=class extends f{constructor(){super(...arguments);this.connectorId="";this._graph=null;this._activeConnectorId="";this._ancestorStack=[];this._selectedGoalId=null;this._loading=!0;this._error=""}connectedCallback(){super.connectedCallback(),this._loadGraph()}async _loadGraph(){try{this._loading=!0,this._error="",this._graph=await M(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[]}catch(e){this._error=e instanceof Error?e.message:"Failed to load setup status"}finally{this._loading=!1}}_findNode(e){return this._graph?e===this._graph.connectorId?this._graph:this._findInDeps(this._graph.dependencies,e):null}_findInDeps(e,s){for(let r of e){if(r.connectorId===s)return r;let o=this._findInDeps(r.dependencies,s);if(o)return o}return null}_expandTo(e){let s=this._ancestorStack.findIndex(r=>r.connectorId===e);s>=0&&(this._ancestorStack=this._ancestorStack.slice(0,s),this._activeConnectorId=e)}_drillInto(e){let s=this._findNode(this._activeConnectorId);s&&(this._ancestorStack=[...this._ancestorStack,{connectorId:this._activeConnectorId,status:s.status,goals:s.goals,dependencies:s.dependencies}],this._activeConnectorId=e)}async _handleCredentialSubmit(e){let{values:s}=e.detail;try{await Q(this._activeConnectorId,s),this._graph=await M(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[],this._selectedGoalId=null}catch{let r=this.renderRoot.querySelector("setup-credential-form");r&&r.resetSubmitting()}}async _handleManualSubmit(e){let{goalName:s,value:r}=e.detail;try{await Q(this._activeConnectorId,{number:r}),this._graph=await M(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[],this._selectedGoalId=null}catch{}}async _handleProviderReady(e,s){try{await Q(this._activeConnectorId,{number:`via:${s}`,provider:s}),this._graph=await M(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[],this._selectedGoalId=null}catch{}}_handleProviderReadyEvent(e){let{goalName:s,connectorId:r}=e.detail;this._handleProviderReady(s,r)}_handleCandidateSelect(e){let{connectorId:s}=e.detail;this._drillInto(s)}_statusSummary(e){switch(e){case"READY":return"configured";case"SETUP_REQUIRED":return"needs setup";case"ERROR":return"error";default:return e}}_renderCollapsedRow(e){return l`
      <div class="collapsed-row" @click=${()=>this._expandTo(e.connectorId)}>
        <span class="collapse-icon">▸</span>
        <span class="connector-name">${e.connectorId}</span>
        <span class="connector-summary">— ${this._statusSummary(e.status)}</span>
        <span class="dep-badges">
          ${e.dependencies.map(s=>l`
            <span class="dep-badge ${s.status==="READY"?"dep-badge--ready":"dep-badge--setup"}">
              ${s.connectorId}
            </span>
          `)}
        </span>
      </div>
    `}_handleGoalClick(e){this._selectedGoalId=e}_renderGoalSidebar(e){let s=o=>o.status==="satisfied"||o.status==="active",r=this._selectedGoalId;return l`
      <nav class="sidebar" aria-label="Goal steps">
        ${e.map(o=>l`
          <div class="sidebar-step ${s(o)?"sidebar-step--clickable":""} ${r===o.id?"sidebar-step--selected":""}"
               @click=${s(o)?()=>this._handleGoalClick(o.id):c}>
            <span class="dot dot--${o.status}"></span>
            <span class="step-label ${o.status==="pending"||o.status==="blocked"?"step-label--muted":""}">${o.label}</span>
          </div>
        `)}
      </nav>
    `}_renderActiveContent(e){if(!e)return l`<setup-status type="ready" message="All goals satisfied"></setup-status>`;switch(e.type){case"credentials":return l`<setup-credential-form
          .fields=${e.fields??[]}
          @credential-submit=${this._handleCredentialSubmit}
        ></setup-credential-form>`;case"capability":return e.candidates&&e.candidates.length>0?l`<setup-candidate-list
            .candidates=${e.candidates}
            @candidate-select=${this._handleCandidateSelect}
            @manual-submit=${this._handleManualSubmit}
            @provider-ready=${this._handleProviderReadyEvent}
          ></setup-candidate-list>`:l`<div>Waiting for a provider to be configured...</div>`;case"setup":return l`<setup-status type="setup" message="Run the setup playbook to complete configuration"></setup-status>`;case"ready":return l`<setup-status type="ready" message="Connector is ready"></setup-status>`;default:return c}}_renderSatisfiedSummary(e){return l`
      <div class="satisfied-summary">
        <div class="summary-label">${e.label}</div>
        <div class="summary-value">✓ ${e.description||"Configured"}</div>
        <button class="change-btn" @click=${()=>this._handleChangeGoal(e.id)}>Change</button>
      </div>
    `}async _handleChangeGoal(e){let s=this._findNode(this._activeConnectorId);if(!(!s||!s.goals.find(o=>o.id===e))){if(e.startsWith("capability:")){for(let n of s._satisfiedWhenProbes??[])n.field&&await ct(this._activeConnectorId,n.field);let o=e.substring(11);await ct(this._activeConnectorId,o.includes("number")?"number":o)}this._graph=await M(this.connectorId),this._selectedGoalId=null}}_buildContentForGoal(e,s){let r=s.goals.find(o=>o.id===e);return r?e===s.activeGoal?.id?s.activeGoal:r.status==="satisfied"&&e.startsWith("credentials:")?s.activeGoal?.type==="credentials"?s.activeGoal:{id:e,type:"credentials",fields:[],providers:null,candidates:null,steps:null}:null:null}render(){if(this._loading)return l`<div class="loading">Loading setup status...</div>`;if(this._error)return l`<div class="error">${this._error}</div>`;if(!this._graph)return c;let e=this._findNode(this._activeConnectorId);if(!e)return l`<div class="error">Connector not found in graph</div>`;let s=!!(this._selectedGoalId&&this._selectedGoalId!==e.activeGoal?.id),r=s?this._buildContentForGoal(this._selectedGoalId,e):e.activeGoal,o=s&&!r?e.goals.find(n=>n.id===this._selectedGoalId):null;return l`
      ${this._ancestorStack.map(n=>this._renderCollapsedRow(n))}
      <div class="active-panel">
        <div class="active-header">${this._activeConnectorId}</div>
        <div class="goal-sidebar">
          ${this._renderGoalSidebar(e.goals)}
          <div class="content">
            ${o?this._renderSatisfiedSummary(o):this._renderActiveContent(r)}
          </div>
        </div>
      </div>
    `}};v.styles=$`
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

    .satisfied-summary { padding: 16px; border-radius: 8px; background: var(--setup-success-bg, #f0fdf4); }
    .satisfied-summary .summary-label { font-size: 13px; color: var(--setup-muted, #666); margin-bottom: 4px; }
    .satisfied-summary .summary-value { font-size: 16px; font-weight: 500; color: var(--setup-success, #16a34a); margin-bottom: 12px; }
    .change-btn {
      padding: 6px 14px; background: none; border: 1px solid var(--setup-border, #d1d5db);
      border-radius: 6px; font-size: 13px; cursor: pointer; color: var(--setup-text, #374151); font-family: inherit;
    }
    .change-btn:hover { background: var(--setup-bg-hover, #f3f4f6); }
  `,h([g({attribute:"connector-id"})],v.prototype,"connectorId",2),h([b()],v.prototype,"_graph",2),h([b()],v.prototype,"_activeConnectorId",2),h([b()],v.prototype,"_ancestorStack",2),h([b()],v.prototype,"_selectedGoalId",2),h([b()],v.prototype,"_loading",2),h([b()],v.prototype,"_error",2),v=h([E("setup-dependency-wizard")],v);export{v as SetupDependencyWizard};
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
