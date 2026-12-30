var je=Object.defineProperty;var Se=Object.getOwnPropertyDescriptor;var d=(n,t,e,s)=>{for(var r=s>1?void 0:s?Se(t,e):t,i=n.length-1,a;i>=0;i--)(a=n[i])&&(r=(s?a(t,e,r):a(r))||r);return s&&r&&je(t,e,r),r};var X=globalThis,W=X.ShadowRoot&&(X.ShadyCSS===void 0||X.ShadyCSS.nativeShadow)&&"adoptedStyleSheets"in Document.prototype&&"replace"in CSSStyleSheet.prototype,ne=Symbol(),ve=new WeakMap,L=class{constructor(t,e,s){if(this._$cssResult$=!0,s!==ne)throw Error("CSSResult is not constructable. Use `unsafeCSS` or `css` instead.");this.cssText=t,this.t=e}get styleSheet(){let t=this.o,e=this.t;if(W&&t===void 0){let s=e!==void 0&&e.length===1;s&&(t=ve.get(e)),t===void 0&&((this.o=t=new CSSStyleSheet).replaceSync(this.cssText),s&&ve.set(e,t))}return t}toString(){return this.cssText}},_e=n=>new L(typeof n=="string"?n:n+"",void 0,ne),f=(n,...t)=>{let e=n.length===1?n[0]:t.reduce((s,r,i)=>s+(a=>{if(a._$cssResult$===!0)return a.cssText;if(typeof a=="number")return a;throw Error("Value passed to 'css' function must be a 'css' function result: "+a+". Use 'unsafeCSS' to pass non-literal values, but take care to ensure page security.")})(r)+n[i+1],n[0]);return new L(e,n,ne)},ye=(n,t)=>{if(W)n.adoptedStyleSheets=t.map(e=>e instanceof CSSStyleSheet?e:e.styleSheet);else for(let e of t){let s=document.createElement("style"),r=X.litNonce;r!==void 0&&s.setAttribute("nonce",r),s.textContent=e.cssText,n.appendChild(s)}},ae=W?n=>n:n=>n instanceof CSSStyleSheet?(t=>{let e="";for(let s of t.cssRules)e+=s.cssText;return _e(e)})(n):n;var{is:ze,defineProperty:qe,getOwnPropertyDescriptor:He,getOwnPropertyNames:Le,getOwnPropertySymbols:De,getPrototypeOf:Fe}=Object,ee=globalThis,$e=ee.trustedTypes,Be=$e?$e.emptyScript:"",Ve=ee.reactiveElementPolyfillSupport,D=(n,t)=>n,F={toAttribute(n,t){switch(t){case Boolean:n=n?Be:null;break;case Object:case Array:n=n==null?n:JSON.stringify(n)}return n},fromAttribute(n,t){let e=n;switch(t){case Boolean:e=n!==null;break;case Number:e=n===null?null:Number(n);break;case Object:case Array:try{e=JSON.parse(n)}catch{e=null}}return e}},te=(n,t)=>!ze(n,t),xe={attribute:!0,type:String,converter:F,reflect:!1,useDefault:!1,hasChanged:te};Symbol.metadata??=Symbol("metadata"),ee.litPropertyMetadata??=new WeakMap;var E=class extends HTMLElement{static addInitializer(t){this._$Ei(),(this.l??=[]).push(t)}static get observedAttributes(){return this.finalize(),this._$Eh&&[...this._$Eh.keys()]}static createProperty(t,e=xe){if(e.state&&(e.attribute=!1),this._$Ei(),this.prototype.hasOwnProperty(t)&&((e=Object.create(e)).wrapped=!0),this.elementProperties.set(t,e),!e.noAccessor){let s=Symbol(),r=this.getPropertyDescriptor(t,s,e);r!==void 0&&qe(this.prototype,t,r)}}static getPropertyDescriptor(t,e,s){let{get:r,set:i}=He(this.prototype,t)??{get(){return this[e]},set(a){this[e]=a}};return{get:r,set(a){let l=r?.call(this);i?.call(this,a),this.requestUpdate(t,l,s)},configurable:!0,enumerable:!0}}static getPropertyOptions(t){return this.elementProperties.get(t)??xe}static _$Ei(){if(this.hasOwnProperty(D("elementProperties")))return;let t=Fe(this);t.finalize(),t.l!==void 0&&(this.l=[...t.l]),this.elementProperties=new Map(t.elementProperties)}static finalize(){if(this.hasOwnProperty(D("finalized")))return;if(this.finalized=!0,this._$Ei(),this.hasOwnProperty(D("properties"))){let e=this.properties,s=[...Le(e),...De(e)];for(let r of s)this.createProperty(r,e[r])}let t=this[Symbol.metadata];if(t!==null){let e=litPropertyMetadata.get(t);if(e!==void 0)for(let[s,r]of e)this.elementProperties.set(s,r)}this._$Eh=new Map;for(let[e,s]of this.elementProperties){let r=this._$Eu(e,s);r!==void 0&&this._$Eh.set(r,e)}this.elementStyles=this.finalizeStyles(this.styles)}static finalizeStyles(t){let e=[];if(Array.isArray(t)){let s=new Set(t.flat(1/0).reverse());for(let r of s)e.unshift(ae(r))}else t!==void 0&&e.push(ae(t));return e}static _$Eu(t,e){let s=e.attribute;return s===!1?void 0:typeof s=="string"?s:typeof t=="string"?t.toLowerCase():void 0}constructor(){super(),this._$Ep=void 0,this.isUpdatePending=!1,this.hasUpdated=!1,this._$Em=null,this._$Ev()}_$Ev(){this._$ES=new Promise(t=>this.enableUpdating=t),this._$AL=new Map,this._$E_(),this.requestUpdate(),this.constructor.l?.forEach(t=>t(this))}addController(t){(this._$EO??=new Set).add(t),this.renderRoot!==void 0&&this.isConnected&&t.hostConnected?.()}removeController(t){this._$EO?.delete(t)}_$E_(){let t=new Map,e=this.constructor.elementProperties;for(let s of e.keys())this.hasOwnProperty(s)&&(t.set(s,this[s]),delete this[s]);t.size>0&&(this._$Ep=t)}createRenderRoot(){let t=this.shadowRoot??this.attachShadow(this.constructor.shadowRootOptions);return ye(t,this.constructor.elementStyles),t}connectedCallback(){this.renderRoot??=this.createRenderRoot(),this.enableUpdating(!0),this._$EO?.forEach(t=>t.hostConnected?.())}enableUpdating(t){}disconnectedCallback(){this._$EO?.forEach(t=>t.hostDisconnected?.())}attributeChangedCallback(t,e,s){this._$AK(t,s)}_$ET(t,e){let s=this.constructor.elementProperties.get(t),r=this.constructor._$Eu(t,s);if(r!==void 0&&s.reflect===!0){let i=(s.converter?.toAttribute!==void 0?s.converter:F).toAttribute(e,s.type);this._$Em=t,i==null?this.removeAttribute(r):this.setAttribute(r,i),this._$Em=null}}_$AK(t,e){let s=this.constructor,r=s._$Eh.get(t);if(r!==void 0&&this._$Em!==r){let i=s.getPropertyOptions(r),a=typeof i.converter=="function"?{fromAttribute:i.converter}:i.converter?.fromAttribute!==void 0?i.converter:F;this._$Em=r;let l=a.fromAttribute(e,i.type);this[r]=l??this._$Ej?.get(r)??l,this._$Em=null}}requestUpdate(t,e,s,r=!1,i){if(t!==void 0){let a=this.constructor;if(r===!1&&(i=this[t]),s??=a.getPropertyOptions(t),!((s.hasChanged??te)(i,e)||s.useDefault&&s.reflect&&i===this._$Ej?.get(t)&&!this.hasAttribute(a._$Eu(t,s))))return;this.C(t,e,s)}this.isUpdatePending===!1&&(this._$ES=this._$EP())}C(t,e,{useDefault:s,reflect:r,wrapped:i},a){s&&!(this._$Ej??=new Map).has(t)&&(this._$Ej.set(t,a??e??this[t]),i!==!0||a!==void 0)||(this._$AL.has(t)||(this.hasUpdated||s||(e=void 0),this._$AL.set(t,e)),r===!0&&this._$Em!==t&&(this._$Eq??=new Set).add(t))}async _$EP(){this.isUpdatePending=!0;try{await this._$ES}catch(e){Promise.reject(e)}let t=this.scheduleUpdate();return t!=null&&await t,!this.isUpdatePending}scheduleUpdate(){return this.performUpdate()}performUpdate(){if(!this.isUpdatePending)return;if(!this.hasUpdated){if(this.renderRoot??=this.createRenderRoot(),this._$Ep){for(let[r,i]of this._$Ep)this[r]=i;this._$Ep=void 0}let s=this.constructor.elementProperties;if(s.size>0)for(let[r,i]of s){let{wrapped:a}=i,l=this[r];a!==!0||this._$AL.has(r)||l===void 0||this.C(r,void 0,i,l)}}let t=!1,e=this._$AL;try{t=this.shouldUpdate(e),t?(this.willUpdate(e),this._$EO?.forEach(s=>s.hostUpdate?.()),this.update(e)):this._$EM()}catch(s){throw t=!1,this._$EM(),s}t&&this._$AE(e)}willUpdate(t){}_$AE(t){this._$EO?.forEach(e=>e.hostUpdated?.()),this.hasUpdated||(this.hasUpdated=!0,this.firstUpdated(t)),this.updated(t)}_$EM(){this._$AL=new Map,this.isUpdatePending=!1}get updateComplete(){return this.getUpdateComplete()}getUpdateComplete(){return this._$ES}shouldUpdate(t){return!0}update(t){this._$Eq&&=this._$Eq.forEach(e=>this._$ET(e,this[e])),this._$EM()}updated(t){}firstUpdated(t){}};E.elementStyles=[],E.shadowRootOptions={mode:"open"},E[D("elementProperties")]=new Map,E[D("finalized")]=new Map,Ve?.({ReactiveElement:E}),(ee.reactiveElementVersions??=[]).push("2.1.2");var he=globalThis,Ee=n=>n,se=he.trustedTypes,we=se?se.createPolicy("lit-html",{createHTML:n=>n}):void 0,Me="$lit$",A=`lit$${Math.random().toFixed(9).slice(2)}$`,Ne="?"+A,Ye=`<${Ne}>`,N=document,V=()=>N.createComment(""),Y=n=>n===null||typeof n!="object"&&typeof n!="function",me=Array.isArray,Ke=n=>me(n)||typeof n?.[Symbol.iterator]=="function",oe=`[ 	
\f\r]`,B=/<(?:(!--|\/[^a-zA-Z])|(\/?[a-zA-Z][^>\s]*)|(\/?$))/g,Ae=/-->/g,Ce=/>/g,R=RegExp(`>|${oe}(?:([^\\s"'>=/]+)(${oe}*=${oe}*(?:[^ 	
\f\r"'\`<>=]|("|')|))|$)`,"g"),ke=/'/g,Ie=/"/g,Pe=/^(?:script|style|textarea|title)$/i,fe=n=>(t,...e)=>({_$litType$:n,strings:t,values:e}),o=fe(1),nt=fe(2),at=fe(3),P=Symbol.for("lit-noChange"),u=Symbol.for("lit-nothing"),Re=new WeakMap,M=N.createTreeWalker(N,129);function Ue(n,t){if(!me(n)||!n.hasOwnProperty("raw"))throw Error("invalid template strings array");return we!==void 0?we.createHTML(t):t}var Je=(n,t)=>{let e=n.length-1,s=[],r,i=t===2?"<svg>":t===3?"<math>":"",a=B;for(let l=0;l<e;l++){let c=n[l],b,_,m=-1,x=0;for(;x<c.length&&(a.lastIndex=x,_=a.exec(c),_!==null);)x=a.lastIndex,a===B?_[1]==="!--"?a=Ae:_[1]!==void 0?a=Ce:_[2]!==void 0?(Pe.test(_[2])&&(r=RegExp("</"+_[2],"g")),a=R):_[3]!==void 0&&(a=R):a===R?_[0]===">"?(a=r??B,m=-1):_[1]===void 0?m=-2:(m=a.lastIndex-_[2].length,b=_[1],a=_[3]===void 0?R:_[3]==='"'?Ie:ke):a===Ie||a===ke?a=R:a===Ae||a===Ce?a=B:(a=R,r=void 0);let w=a===R&&n[l+1].startsWith("/>")?" ":"";i+=a===B?c+Ye:m>=0?(s.push(b),c.slice(0,m)+Me+c.slice(m)+A+w):c+A+(m===-2?l:w)}return[Ue(n,i+(n[e]||"<?>")+(t===2?"</svg>":t===3?"</math>":"")),s]},K=class n{constructor({strings:t,_$litType$:e},s){let r;this.parts=[];let i=0,a=0,l=t.length-1,c=this.parts,[b,_]=Je(t,e);if(this.el=n.createElement(b,s),M.currentNode=this.el.content,e===2||e===3){let m=this.el.content.firstChild;m.replaceWith(...m.childNodes)}for(;(r=M.nextNode())!==null&&c.length<l;){if(r.nodeType===1){if(r.hasAttributes())for(let m of r.getAttributeNames())if(m.endsWith(Me)){let x=_[a++],w=r.getAttribute(m).split(A),Z=/([.?@])?(.*)/.exec(x);c.push({type:1,index:i,name:Z[2],strings:w,ctor:Z[1]==="."?ce:Z[1]==="?"?le:Z[1]==="@"?pe:z}),r.removeAttribute(m)}else m.startsWith(A)&&(c.push({type:6,index:i}),r.removeAttribute(m));if(Pe.test(r.tagName)){let m=r.textContent.split(A),x=m.length-1;if(x>0){r.textContent=se?se.emptyScript:"";for(let w=0;w<x;w++)r.append(m[w],V()),M.nextNode(),c.push({type:2,index:++i});r.append(m[x],V())}}}else if(r.nodeType===8)if(r.data===Ne)c.push({type:2,index:i});else{let m=-1;for(;(m=r.data.indexOf(A,m+1))!==-1;)c.push({type:7,index:i}),m+=A.length-1}i++}}static createElement(t,e){let s=N.createElement("template");return s.innerHTML=t,s}};function S(n,t,e=n,s){if(t===P)return t;let r=s!==void 0?e._$Co?.[s]:e._$Cl,i=Y(t)?void 0:t._$litDirective$;return r?.constructor!==i&&(r?._$AO?.(!1),i===void 0?r=void 0:(r=new i(n),r._$AT(n,e,s)),s!==void 0?(e._$Co??=[])[s]=r:e._$Cl=r),r!==void 0&&(t=S(n,r._$AS(n,t.values),r,s)),t}var de=class{constructor(t,e){this._$AV=[],this._$AN=void 0,this._$AD=t,this._$AM=e}get parentNode(){return this._$AM.parentNode}get _$AU(){return this._$AM._$AU}u(t){let{el:{content:e},parts:s}=this._$AD,r=(t?.creationScope??N).importNode(e,!0);M.currentNode=r;let i=M.nextNode(),a=0,l=0,c=s[0];for(;c!==void 0;){if(a===c.index){let b;c.type===2?b=new J(i,i.nextSibling,this,t):c.type===1?b=new c.ctor(i,c.name,c.strings,this,t):c.type===6&&(b=new ue(i,this,t)),this._$AV.push(b),c=s[++l]}a!==c?.index&&(i=M.nextNode(),a++)}return M.currentNode=N,r}p(t){let e=0;for(let s of this._$AV)s!==void 0&&(s.strings!==void 0?(s._$AI(t,s,e),e+=s.strings.length-2):s._$AI(t[e])),e++}},J=class n{get _$AU(){return this._$AM?._$AU??this._$Cv}constructor(t,e,s,r){this.type=2,this._$AH=u,this._$AN=void 0,this._$AA=t,this._$AB=e,this._$AM=s,this.options=r,this._$Cv=r?.isConnected??!0}get parentNode(){let t=this._$AA.parentNode,e=this._$AM;return e!==void 0&&t?.nodeType===11&&(t=e.parentNode),t}get startNode(){return this._$AA}get endNode(){return this._$AB}_$AI(t,e=this){t=S(this,t,e),Y(t)?t===u||t==null||t===""?(this._$AH!==u&&this._$AR(),this._$AH=u):t!==this._$AH&&t!==P&&this._(t):t._$litType$!==void 0?this.$(t):t.nodeType!==void 0?this.T(t):Ke(t)?this.k(t):this._(t)}O(t){return this._$AA.parentNode.insertBefore(t,this._$AB)}T(t){this._$AH!==t&&(this._$AR(),this._$AH=this.O(t))}_(t){this._$AH!==u&&Y(this._$AH)?this._$AA.nextSibling.data=t:this.T(N.createTextNode(t)),this._$AH=t}$(t){let{values:e,_$litType$:s}=t,r=typeof s=="number"?this._$AC(t):(s.el===void 0&&(s.el=K.createElement(Ue(s.h,s.h[0]),this.options)),s);if(this._$AH?._$AD===r)this._$AH.p(e);else{let i=new de(r,this),a=i.u(this.options);i.p(e),this.T(a),this._$AH=i}}_$AC(t){let e=Re.get(t.strings);return e===void 0&&Re.set(t.strings,e=new K(t)),e}k(t){me(this._$AH)||(this._$AH=[],this._$AR());let e=this._$AH,s,r=0;for(let i of t)r===e.length?e.push(s=new n(this.O(V()),this.O(V()),this,this.options)):s=e[r],s._$AI(i),r++;r<e.length&&(this._$AR(s&&s._$AB.nextSibling,r),e.length=r)}_$AR(t=this._$AA.nextSibling,e){for(this._$AP?.(!1,!0,e);t!==this._$AB;){let s=Ee(t).nextSibling;Ee(t).remove(),t=s}}setConnected(t){this._$AM===void 0&&(this._$Cv=t,this._$AP?.(t))}},z=class{get tagName(){return this.element.tagName}get _$AU(){return this._$AM._$AU}constructor(t,e,s,r,i){this.type=1,this._$AH=u,this._$AN=void 0,this.element=t,this.name=e,this._$AM=r,this.options=i,s.length>2||s[0]!==""||s[1]!==""?(this._$AH=Array(s.length-1).fill(new String),this.strings=s):this._$AH=u}_$AI(t,e=this,s,r){let i=this.strings,a=!1;if(i===void 0)t=S(this,t,e,0),a=!Y(t)||t!==this._$AH&&t!==P,a&&(this._$AH=t);else{let l=t,c,b;for(t=i[0],c=0;c<i.length-1;c++)b=S(this,l[s+c],e,c),b===P&&(b=this._$AH[c]),a||=!Y(b)||b!==this._$AH[c],b===u?t=u:t!==u&&(t+=(b??"")+i[c+1]),this._$AH[c]=b}a&&!r&&this.j(t)}j(t){t===u?this.element.removeAttribute(this.name):this.element.setAttribute(this.name,t??"")}},ce=class extends z{constructor(){super(...arguments),this.type=3}j(t){this.element[this.name]=t===u?void 0:t}},le=class extends z{constructor(){super(...arguments),this.type=4}j(t){this.element.toggleAttribute(this.name,!!t&&t!==u)}},pe=class extends z{constructor(t,e,s,r,i){super(t,e,s,r,i),this.type=5}_$AI(t,e=this){if((t=S(this,t,e,0)??u)===P)return;let s=this._$AH,r=t===u&&s!==u||t.capture!==s.capture||t.once!==s.once||t.passive!==s.passive,i=t!==u&&(s===u||r);r&&this.element.removeEventListener(this.name,this,s),i&&this.element.addEventListener(this.name,this,t),this._$AH=t}handleEvent(t){typeof this._$AH=="function"?this._$AH.call(this.options?.host??this.element,t):this._$AH.handleEvent(t)}},ue=class{constructor(t,e,s){this.element=t,this.type=6,this._$AN=void 0,this._$AM=e,this.options=s}get _$AU(){return this._$AM._$AU}_$AI(t){S(this,t)}};var Qe=he.litHtmlPolyfillSupport;Qe?.(K,J),(he.litHtmlVersions??=[]).push("3.3.3");var Oe=(n,t,e)=>{let s=e?.renderBefore??t,r=s._$litPart$;if(r===void 0){let i=e?.renderBefore??null;s._$litPart$=r=new J(t.insertBefore(V(),i),i,void 0,e??{})}return r._$AI(n),r};var ge=globalThis,h=class extends E{constructor(){super(...arguments),this.renderOptions={host:this},this._$Do=void 0}createRenderRoot(){let t=super.createRenderRoot();return this.renderOptions.renderBefore??=t.firstChild,t}update(t){let e=this.render();this.hasUpdated||(this.renderOptions.isConnected=this.isConnected),super.update(t),this._$Do=Oe(e,this.renderRoot,this.renderOptions)}connectedCallback(){super.connectedCallback(),this._$Do?.setConnected(!0)}disconnectedCallback(){super.disconnectedCallback(),this._$Do?.setConnected(!1)}render(){return P}};h._$litElement$=!0,h.finalized=!0,ge.litElementHydrateSupport?.({LitElement:h});var Ze=ge.litElementPolyfillSupport;Ze?.({LitElement:h});(ge.litElementVersions??=[]).push("4.2.2");var g=n=>(t,e)=>{e!==void 0?e.addInitializer(()=>{customElements.define(n,t)}):customElements.define(n,t)};var Xe={attribute:!0,type:String,converter:F,reflect:!1,hasChanged:te},We=(n=Xe,t,e)=>{let{kind:s,metadata:r}=e,i=globalThis.litPropertyMetadata.get(r);if(i===void 0&&globalThis.litPropertyMetadata.set(r,i=new Map),s==="setter"&&((n=Object.create(n)).wrapped=!0),i.set(e.name,n),s==="accessor"){let{name:a}=e;return{set(l){let c=t.get.call(this);t.set.call(this,l),this.requestUpdate(a,c,n,!0,l)},init(l){return l!==void 0&&this.C(a,void 0,n,l),l}}}if(s==="setter"){let{name:a}=e;return function(l){let c=this[a];t.call(this,l),this.requestUpdate(a,c,n,!0,l)}}throw Error("Unsupported decorator location: "+s)};function p(n){return(t,e)=>typeof e=="object"?We(n,t,e):((s,r,i)=>{let a=r.hasOwnProperty(i);return r.constructor.createProperty(i,s),a?Object.getOwnPropertyDescriptor(r,i):void 0})(n,t,e)}function v(n){return p({...n,state:!0,attribute:!1})}var Q="/api/connectors/lifecycle/credential-form";async function U(n){let t=await fetch(`${Q}/setup-graph?connector=${encodeURIComponent(n)}`);if(!t.ok)throw new Error(`Setup graph fetch failed: ${t.status}`);return t.json()}async function be(n,t){let e=await fetch(`${Q}/delete-credential?connector=${encodeURIComponent(n)}&field=${encodeURIComponent(t)}`,{method:"POST"});if(!e.ok)throw new Error(`Credential delete failed: ${e.status}`);return e.json()}async function Ge(n){let t=await fetch(`${Q}/clear-credentials?connector=${encodeURIComponent(n)}`,{method:"POST"});if(!t.ok)throw new Error(`Clear credentials failed: ${t.status}`);return t.json()}async function Te(n,t){let e=await fetch(`${Q}/remove-instance?connector=${encodeURIComponent(n)}&instance=${encodeURIComponent(t)}`,{method:"POST"});if(!e.ok)throw new Error(`Remove instance failed: ${e.status}`);return e.json()}async function ie(n,t){let e=await fetch(`${Q}/submit-credentials-for?connector=${encodeURIComponent(n)}`,{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify(t)});if(!e.ok)throw new Error(`Credential submission failed: ${e.status}`);return e.json()}var O=class extends h{constructor(){super(...arguments);this.fields=[];this._submitting=!1}resetSubmitting(){this._submitting=!1}_handleSubmit(e){e.preventDefault();let s=e.target,r=new FormData(s),i={};for(let[a,l]of r.entries())typeof l=="string"&&l.trim()&&(i[a]=l.trim());this._submitting=!0,this.dispatchEvent(new CustomEvent("credential-submit",{bubbles:!0,composed:!0,detail:{values:i}}))}_sourceLabel(e){switch(e){case"config":return"from config";case"environment":return"from environment";default:return""}}render(){let e=this.fields.some(s=>!s.readOnly);return o`
      <form @submit=${this._handleSubmit}>
        ${this.fields.map(s=>o`
          <div class="form-group">
            <label class="${s.required&&!s.readOnly?"required":""}">
              ${s.label}
              ${s.readOnly&&s.source?o`<span class="source-badge">${this._sourceLabel(s.source)}</span>`:""}
            </label>
            ${s.help?o`<div class="help">${s.help}</div>`:""}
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
    `}};O.styles=f`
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
  `,d([p({attribute:!1})],O.prototype,"fields",2),d([v()],O.prototype,"_submitting",2),O=d([g("setup-credential-form")],O);var G=class extends h{constructor(){super(...arguments);this.candidates=[];this._expandedManual=null}_selectReadyProvider(e,s){this.dispatchEvent(new CustomEvent("provider-ready",{bubbles:!0,composed:!0,detail:{goalName:e,connectorId:s}}))}_selectProvider(e,s){this.dispatchEvent(new CustomEvent("candidate-select",{bubbles:!0,composed:!0,detail:{goalName:e,connectorId:s}}))}_toggleManual(e){this._expandedManual=this._expandedManual===e?null:e}_submitManual(e,s){e.preventDefault();let i=e.target.querySelector("input");i?.value.trim()&&this.dispatchEvent(new CustomEvent("manual-submit",{bubbles:!0,composed:!0,detail:{goalName:s,value:i.value.trim()}}))}render(){return o`${this.candidates.map(e=>o`
      <div class="candidate ${e.available?"candidate--available":"candidate--unavailable"}"
           @click=${e.available?()=>this._toggleManual(e.goalName):u}>
        <div class="candidate-name">${e.description??e.goalName}</div>
        ${!e.available&&e.unmetRequires.length>0?o`
          <div class="unmet">
            <span class="unmet-label">Requires:</span> ${e.unmetRequires.join(", ")}
          </div>
        `:u}
        ${e.available&&this._expandedManual===e.goalName?o`
          <form class="manual-form" @click=${s=>s.stopPropagation()} @submit=${s=>this._submitManual(s,e.goalName)}>
            <input type="text" placeholder="e.g. +447700900001" required />
            <button type="submit">Use this number</button>
          </form>
        `:u}
        ${e.providers.length>0?o`
          <div>
            ${e.providers.map(s=>o`
              <span class="provider-pill ${s.status==="READY"?"provider-pill--ready provider-pill--actionable":""}"
                    @click=${r=>{r.stopPropagation(),s.status==="READY"?this._selectReadyProvider(e.goalName,s.connectorId):this._selectProvider(e.goalName,s.connectorId)}}>
                ${s.status==="READY"?"\u2713 ":""}${s.label??s.connectorId}${s.status==="READY"?" \u2014 Use":""}
              </span>
            `)}
          </div>
        `:u}
      </div>
    `)}`}};G.styles=f`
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
  `,d([p({attribute:!1})],G.prototype,"candidates",2),d([v()],G.prototype,"_expandedManual",2),G=d([g("setup-candidate-list")],G);var C=class extends h{constructor(){super(...arguments);this.instances=[];this.nameFieldLabel="Instance";this.showAddForm=!1}_handleAdd(){this.dispatchEvent(new CustomEvent("instance-add",{bubbles:!0,composed:!0}))}_handleRemove(e){this.dispatchEvent(new CustomEvent("instance-remove",{bubbles:!0,composed:!0,detail:{instanceName:e}}))}render(){return o`
      <div class="header">
        <span class="title">${this.nameFieldLabel}s</span>
        <button class="add-btn" @click=${this._handleAdd}>+ Add another</button>
      </div>
      ${this.instances.length===0?o`<div class="empty">No instances configured yet.</div>`:this.instances.map(e=>o`
          <div class="instance-row">
            <span class="instance-name">${e.name}</span>
            <span class="status-badge status-badge--${e.status}">${e.status}</span>
            <button class="remove-btn" @click=${()=>this._handleRemove(e.name)}>Remove</button>
          </div>
        `)}
    `}};C.styles=f`
    :host { display: block; }
    .header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; }
    .title { font-size: 14px; font-weight: 600; color: var(--setup-text, #374151); }
    .add-btn {
      padding: 4px 12px; background: var(--setup-accent, #2563eb); color: #fff;
      border: none; border-radius: 6px; font-size: 12px; cursor: pointer; font-family: inherit;
    }
    .add-btn:hover { opacity: 0.9; }
    .instance-row {
      display: flex; align-items: center; gap: 10px; padding: 10px 12px;
      border: 1px solid var(--setup-border, #e5e7eb); border-radius: 6px; margin-bottom: 6px;
    }
    .instance-name { flex: 1; font-size: 14px; font-weight: 500; }
    .status-badge {
      font-size: 11px; padding: 2px 8px; border-radius: 10px; font-weight: 500;
    }
    .status-badge--READY { background: var(--setup-success-bg, #f0fdf4); color: var(--setup-success, #16a34a); }
    .status-badge--UNCONFIGURED { background: var(--setup-warning-bg, #fffbeb); color: var(--setup-warning, #d97706); }
    .status-badge--ERROR { background: var(--setup-danger-bg, #fef2f2); color: var(--setup-danger, #dc2626); }
    .remove-btn {
      padding: 2px 8px; background: none; border: 1px solid var(--setup-border, #d1d5db);
      border-radius: 4px; font-size: 11px; cursor: pointer; color: var(--setup-muted, #666); font-family: inherit;
    }
    .remove-btn:hover { background: var(--setup-danger-bg, #fef2f2); color: var(--setup-danger, #dc2626); border-color: var(--setup-danger, #dc2626); }
    .empty { font-size: 13px; color: var(--setup-muted, #666); padding: 12px 0; }
  `,d([p({attribute:!1})],C.prototype,"instances",2),d([p()],C.prototype,"nameFieldLabel",2),d([p({type:Boolean})],C.prototype,"showAddForm",2),C=d([g("setup-instance-list")],C);var T=class extends h{constructor(){super(...arguments);this.type="setup";this.message=""}render(){let e=this.type==="ready"?"\u2713":"\u2699";return o`<div class="content"><span class="icon">${e}</span> ${this.message}</div>`}};T.styles=f`
    :host { display: block; padding: 16px; border-radius: 8px; }
    :host([type="ready"]) { background: var(--setup-success-bg, #f0fdf4); color: var(--setup-success, #16a34a); }
    :host([type="setup"]) { background: var(--setup-info-bg, #eff6ff); color: var(--setup-accent, #2563eb); }
    .icon { font-size: 20px; margin-right: 8px; }
    .content { display: flex; align-items: center; font-size: 14px; }
  `,d([p()],T.prototype,"type",2),d([p()],T.prototype,"message",2),T=d([g("setup-status")],T);var $=class extends h{constructor(){super(...arguments);this.name="";this.label="";this.placeholder="";this.required=!1;this._submitting=!1}_handleSubmit(e){e.preventDefault();let s=e.target.querySelector("input");s?.value.trim()&&(this._submitting=!0,this.dispatchEvent(new CustomEvent("step-complete",{bubbles:!0,composed:!0,detail:{stepId:this.name,values:{[this.name]:s.value.trim()}}})))}render(){return o`
      <form @submit=${this._handleSubmit}>
        <label class="${this.required?"required":""}">${this.label||this.name}</label>
        <input name=${this.name} type="text" placeholder=${this.placeholder} ?required=${this.required} />
        <button type="submit" ?disabled=${this._submitting}>${this._submitting?"Saving...":"Continue"}</button>
      </form>
    `}};$.styles=f`
    :host { display: block; }
    label { display: block; font-weight: 500; margin-bottom: 4px; font-size: 14px; }
    input {
      width: 100%; box-sizing: border-box; padding: 8px 12px;
      border: 1px solid var(--setup-border, #ccc); border-radius: 6px; font-size: 14px;
    }
    input:focus { outline: none; border-color: var(--setup-accent, #2563eb); box-shadow: 0 0 0 2px rgba(37,99,235,0.15); }
    .required::after { content: ' *'; color: var(--setup-danger, #dc2626); }
    button {
      margin-top: 12px; padding: 10px 20px; background: var(--setup-accent, #2563eb); color: #fff;
      border: none; border-radius: 6px; font-size: 14px; cursor: pointer;
    }
    button:disabled { opacity: 0.5; cursor: not-allowed; }
  `,d([p()],$.prototype,"name",2),d([p()],$.prototype,"label",2),d([p()],$.prototype,"placeholder",2),d([p({type:Boolean})],$.prototype,"required",2),d([v()],$.prototype,"_submitting",2),$=d([g("setup-step-prompt")],$);var k=class extends h{constructor(){super(...arguments);this.timeout="120s";this.pattern="";this._remaining=0;this._timer=null}connectedCallback(){super.connectedCallback();let e=this.timeout.match(/^(\d+)/);this._remaining=e?parseInt(e[1]):120,this._timer=setInterval(()=>{this._remaining--,this._remaining<=0&&this._timer&&(clearInterval(this._timer),this._timer=null,this.dispatchEvent(new CustomEvent("step-complete",{bubbles:!0,composed:!0,detail:{stepId:"wait-for-sms",values:{expired:!0}}})))},1e3)}disconnectedCallback(){super.disconnectedCallback(),this._timer&&(clearInterval(this._timer),this._timer=null)}render(){let e=Math.floor(this._remaining/60),s=this._remaining%60;return o`
      <div class="spinner"></div>
      <div class="countdown">${e}:${s.toString().padStart(2,"0")}</div>
      <div class="label">Waiting for verification code...</div>
    `}};k.styles=f`
    :host { display: block; text-align: center; padding: 24px; }
    .spinner { width: 32px; height: 32px; border: 3px solid var(--setup-border, #e5e7eb); border-top-color: var(--setup-accent, #2563eb); border-radius: 50%; animation: spin 0.8s linear infinite; margin: 0 auto 16px; }
    @keyframes spin { to { transform: rotate(360deg); } }
    .countdown { font-size: 24px; font-weight: 600; color: var(--setup-text, #374151); }
    .label { font-size: 14px; color: var(--setup-muted, #666); margin-top: 8px; }
  `,d([p()],k.prototype,"timeout",2),d([p()],k.prototype,"pattern",2),d([v()],k.prototype,"_remaining",2),k=d([g("setup-step-wait")],k);var j=class extends h{constructor(){super(...arguments);this.label="";this.options=[]}_select(e){this.dispatchEvent(new CustomEvent("step-complete",{bubbles:!0,composed:!0,detail:{stepId:"select-number",values:{number:e}}}))}render(){return o`
      <div class="label">${this.label||"Select an option"}</div>
      ${this.options.map(e=>o`<div class="option" @click=${()=>this._select(e)}>${e}</div>`)}
    `}};j.styles=f`
    :host { display: block; }
    .label { font-weight: 500; font-size: 14px; margin-bottom: 8px; }
    .option { padding: 12px 16px; border: 1px solid var(--setup-border, #e5e7eb); border-radius: 8px; margin-bottom: 8px; cursor: pointer; font-size: 14px; }
    .option:hover { background: var(--setup-bg-hover, #f9fafb); border-color: var(--setup-accent, #2563eb); }
  `,d([p()],j.prototype,"label",2),d([p({attribute:!1})],j.prototype,"options",2),j=d([g("setup-step-picker")],j);var q=class extends h{constructor(){super(...arguments);this.reason=""}_retry(){this.dispatchEvent(new CustomEvent("step-retry",{bubbles:!0,composed:!0}))}render(){return o`
      <div class="icon">&#9888;</div>
      <div class="reason">${this.reason||"Manual intervention required"}</div>
      <button @click=${this._retry}>Retry</button>
    `}};q.styles=f`
    :host { display: block; padding: 16px; background: var(--setup-warning-bg, #fffbeb); border-radius: 8px; border: 1px solid var(--setup-warning, #d97706); }
    .icon { font-size: 20px; margin-bottom: 8px; }
    .reason { font-size: 14px; color: var(--setup-text, #374151); margin-bottom: 12px; }
    button { padding: 8px 16px; background: var(--setup-accent, #2563eb); color: #fff; border: none; border-radius: 6px; font-size: 13px; cursor: pointer; }
  `,d([p()],q.prototype,"reason",2),q=d([g("setup-step-intervention")],q);var I=class extends h{constructor(){super(...arguments);this.stepType="";this.capability="";this.operation=""}render(){return this.stepType==="capability-check"?o`<div class="auto"><div class="spinner"></div> Checking ${this.capability}${this.operation?"/"+this.operation:""}...</div>`:o`<div class="auto"><div class="spinner"></div> Executing...</div>`}};I.styles=f`
    :host { display: block; padding: 12px; }
    .auto { display: flex; align-items: center; gap: 8px; font-size: 14px; color: var(--setup-muted, #666); }
    .spinner { width: 16px; height: 16px; border: 2px solid var(--setup-border, #e5e7eb); border-top-color: var(--setup-accent, #2563eb); border-radius: 50%; animation: spin 0.6s linear infinite; }
    @keyframes spin { to { transform: rotate(360deg); } }
  `,d([p()],I.prototype,"stepType",2),d([p()],I.prototype,"capability",2),d([p()],I.prototype,"operation",2),I=d([g("setup-step-auto")],I);var H=class extends h{constructor(){super(...arguments);this.step=null}render(){if(!this.step||this.step.status==="pending"||this.step.status==="completed")return u;let e=this.step.uiParams??{};switch(this.step.id){case"prompt-field":case"credential-input":return o`<setup-step-prompt
          name=${e.name??""} label=${e.label??""}
          placeholder=${e.placeholder??""} ?required=${!!e.required}>
        </setup-step-prompt>`;case"wait-for-sms":return o`<setup-step-wait
          timeout=${e.timeout??"120s"} pattern=${e.pattern??""}>
        </setup-step-wait>`;case"select-number":return o`<setup-step-picker label=${e.label??""} .options=${e.options??[]}></setup-step-picker>`;case"request-intervention":return o`<setup-step-intervention reason=${e.reason??""}></setup-step-intervention>`;case"json-rpc":case"capability-check":return o`<setup-step-auto stepType=${this.step.id}
          capability=${e.capability??""} operation=${e.operation??""}>
        </setup-step-auto>`;default:return o`<setup-step-auto stepType=${this.step.id}></setup-step-auto>`}}};H.styles=f`
    :host { display: block; }
  `,d([p({attribute:!1})],H.prototype,"step",2),H=d([g("setup-step-renderer")],H);var y=class extends h{constructor(){super(...arguments);this.connectorId="";this._graph=null;this._activeConnectorId="";this._ancestorStack=[];this._selectedGoalId=null;this._loading=!0;this._error="";this._submitError="";this._submitting=!1;this._addingInstance=!1;this._adjacencyMap=new Map}connectedCallback(){super.connectedCallback(),this._loadGraph()}async _loadGraph(){try{this._loading=!0,this._error="",this._graph=await U(this.connectorId),this._adjacencyMap=this._buildAdjacencyMap(this._graph.edges),this._activeConnectorId=this.connectorId,this._ancestorStack=[]}catch(e){this._error=e instanceof Error?e.message:"Failed to load setup status"}finally{this._loading=!1}}_buildAdjacencyMap(e){let s=new Map;for(let r of e??[])s.has(r.from)||s.set(r.from,[]),s.get(r.from).push({to:r.to,type:r.type});return s}_classifyCascade(e){let s=[],r=!1,i=[e],a=new Set;for(;i.length>0;){let l=i.shift();if(!a.has(l)){a.add(l);for(let c of this._adjacencyMap.get(l)??[])s.push({goalId:c.to,type:c.type}),(c.type==="named"||c.type==="capability")&&(r=!0),i.push(c.to)}}return{affected:s,cascading:r}}_applyCascadeDisplay(e){if(!this._graph)return;let s={lifecycle:"re-validating",named:"re-checking",capability:"re-checking"},r=new Map(e.map(i=>[i.goalId,s[i.type]??"re-validating"]));this._graph={...this._graph,goals:this._graph.goals.map(i=>r.has(i.id)?{...i,status:r.get(i.id)}:i)}}_reconcile(e){this._graph=e,this._adjacencyMap=this._buildAdjacencyMap(e.edges),this.requestUpdate()}_findNode(e){return this._graph?e===this._graph.connectorId?this._graph:this._findInDeps(this._graph.dependencies,e):null}_findInDeps(e,s){for(let r of e){if(r.connectorId===s)return r;let i=this._findInDeps(r.dependencies,s);if(i)return i}return null}_expandTo(e){let s=this._ancestorStack.findIndex(r=>r.connectorId===e);s>=0&&(this._ancestorStack=this._ancestorStack.slice(0,s),this._activeConnectorId=e)}async _drillInto(e){let s=this._findNode(this._activeConnectorId);if(s){if(this._ancestorStack=[...this._ancestorStack,{connectorId:this._activeConnectorId,status:s.status,goals:s.goals,dependencies:s.dependencies}],!this._findNode(e)){let r=await U(e);this._graph&&(this._graph={...this._graph,dependencies:[...this._graph.dependencies,{connectorId:r.connectorId,reason:"provider",status:r.status,goals:r.goals,activeGoal:r.activeGoal,dependencies:r.dependencies}]})}this._activeConnectorId=e}}async _handleCredentialSubmit(e){let{values:s}=e.detail;this._submitError="";let r=this._graph?.activeGoal?.id;if(r&&this._adjacencyMap.size>0){let{affected:i,cascading:a}=this._classifyCascade(r);i.length>0&&this._applyCascadeDisplay(i),a&&(this._submitting=!0)}else this._submitting=!0;try{let i=await ie(this._activeConnectorId,s);this._reconcile(i),this._activeConnectorId=this.connectorId,this._ancestorStack=[],this._selectedGoalId=null,this._addingInstance=!1}catch(i){this._submitError=i instanceof Error?i.message:"Failed to save credentials";let a=this.renderRoot.querySelector("setup-credential-form");a&&a.resetSubmitting(),this._graph=await U(this.connectorId),this._adjacencyMap=this._buildAdjacencyMap(this._graph.edges)}finally{this._submitting=!1}}async _handleManualSubmit(e){let{goalName:s,value:r}=e.detail;this._submitError="",this._submitting=!0;try{await ie(this._activeConnectorId,{number:r}),this._graph=await U(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[],this._selectedGoalId=null}catch(i){this._submitError=i instanceof Error?i.message:"Failed to save"}finally{this._submitting=!1}}async _handleProviderReady(e,s){this._submitError="",this._submitting=!0;try{await ie(this._activeConnectorId,{number:`via:${s}`,provider:s}),this._graph=await U(this.connectorId),this._activeConnectorId=this.connectorId,this._ancestorStack=[],this._selectedGoalId=null}catch(r){this._submitError=r instanceof Error?r.message:"Failed to select provider"}finally{this._submitting=!1}}_handleProviderReadyEvent(e){let{goalName:s,connectorId:r}=e.detail;this._handleProviderReady(s,r)}_handleCandidateSelect(e){let{connectorId:s}=e.detail;this._drillInto(s)}async _handleInstanceRemove(e){let{instanceName:s}=e.detail;this._submitting=!0;try{let r=await Te(this._activeConnectorId,s);this._reconcile(r)}catch(r){this._submitError=r instanceof Error?r.message:"Failed to remove instance"}finally{this._submitting=!1}}_handleInstanceAdd(){this._addingInstance=!0,this._selectedGoalId=null}_statusSummary(e){switch(e){case"READY":return"configured";case"SETUP_REQUIRED":return"needs setup";case"ERROR":return"error";default:return e}}_renderCollapsedRow(e){return o`
      <div class="collapsed-row" @click=${()=>this._expandTo(e.connectorId)}>
        <span class="collapse-icon">▸</span>
        <span class="connector-name">${e.connectorId}</span>
        <span class="connector-summary">— ${this._statusSummary(e.status)}</span>
        <span class="dep-badges">
          ${e.dependencies.map(s=>o`
            <span class="dep-badge ${s.status==="READY"?"dep-badge--ready":"dep-badge--setup"}">
              ${s.connectorId}
            </span>
          `)}
        </span>
      </div>
    `}_handleGoalClick(e){this._selectedGoalId=e,this._submitError=""}_renderGoalSidebar(e){let s=i=>i.status==="satisfied"||i.status==="active",r=this._selectedGoalId;return o`
      <nav class="sidebar" aria-label="Goal steps">
        ${e.map(i=>o`
          <div class="sidebar-step ${s(i)?"sidebar-step--clickable":""} ${r===i.id?"sidebar-step--selected":""}"
               @click=${s(i)?()=>this._handleGoalClick(i.id):u}>
            <span class="dot dot--${i.status}"></span>
            <span class="step-label ${i.status==="pending"||i.status==="blocked"?"step-label--muted":""}">${i.label}</span>
          </div>
        `)}
      </nav>
    `}_renderActiveContent(e){if(!e)return o`<setup-status type="ready" message="All goals satisfied"></setup-status>`;switch(e.type){case"credentials":return o`<setup-credential-form
          .fields=${e.fields??[]}
          @credential-submit=${this._handleCredentialSubmit}
        ></setup-credential-form>`;case"capability":return e.candidates&&e.candidates.length>0?o`<setup-candidate-list
            .candidates=${e.candidates}
            @candidate-select=${this._handleCandidateSelect}
            @manual-submit=${this._handleManualSubmit}
            @provider-ready=${this._handleProviderReadyEvent}
          ></setup-candidate-list>`:o`<div>Waiting for a provider to be configured...</div>`;case"connectivity":{let s=e.connectivity;if(!s)return u;let r=s.status==="connected";return o`
          <div class="connectivity-check">
            <div class="connectivity-icon ${r?"connectivity--ok":"connectivity--error"}">
              ${r?"\u2713":"\u2717"}
            </div>
            <div class="connectivity-message">${s.message}</div>
            ${s.retryable?o`
              <button class="change-btn" @click=${()=>this._loadGraph()}>Retry</button>
            `:""}
          </div>
        `}case"setup":{let s=e.steps??[],r=s.find(i=>i.status==="current"||i.status==="active")??s[0]??null;return r?o`
          <div class="step-progress">
            ${s.map((i,a)=>o`
              <span class="step-dot ${i.status==="active"||i.status==="current"?"step-dot--active":i.status==="completed"?"step-dot--done":"step-dot--pending"}"
                    title=${i.label}>${a+1}</span>
            `)}
          </div>
          <setup-step-renderer .step=${r}
            @step-complete=${()=>this._loadGraph()}
            @step-retry=${()=>this._loadGraph()}></setup-step-renderer>
        `:o`<setup-status type="setup" message="Run the setup playbook to complete configuration"></setup-status>`}case"ready":{let s=this._graph?.variables?.instances,r=this._graph?.variables?.nameFieldLabel;return s&&s.length>0?o`
            <setup-status type="ready" message="Connector is ready"></setup-status>
            <div style="margin-top:16px">
              <setup-instance-list
                .instances=${s}
                .nameFieldLabel=${r??"Instance"}
                @instance-remove=${this._handleInstanceRemove}
                @instance-add=${this._handleInstanceAdd}
              ></setup-instance-list>
            </div>
          `:o`<setup-status type="ready" message="Connector is ready"></setup-status>`}default:return u}}_renderAddInstanceForm(){let e=this._graph?.variables?.addInstanceFields??[],s=this._graph?.variables?.nameFieldLabel??"Instance";return o`
      <div>
        <div style="display:flex;align-items:center;justify-content:space-between;margin-bottom:12px">
          <span style="font-size:14px;font-weight:600">Add ${s}</span>
          <button class="change-btn" @click=${()=>{this._addingInstance=!1}}>Cancel</button>
        </div>
        <setup-credential-form
          .fields=${e}
          @credential-submit=${this._handleCredentialSubmit}
        ></setup-credential-form>
      </div>
    `}_renderSatisfiedSummary(e){let s=this._graph?.variables?.instances,r=this._graph?.variables?.nameFieldLabel;return e.id.startsWith("credentials:")&&s&&s.length>0?o`
        <setup-instance-list
          .instances=${s}
          .nameFieldLabel=${r??"Instance"}
          @instance-remove=${this._handleInstanceRemove}
          @instance-add=${this._handleInstanceAdd}
        ></setup-instance-list>
      `:o`
      <div class="satisfied-summary">
        <div class="summary-label">${e.label}</div>
        <div class="summary-value">✓ ${e.description||"Configured"}</div>
        <button class="change-btn" @click=${()=>this._handleChangeGoal(e.id)}>Change</button>
      </div>
    `}async _handleChangeGoal(e){let s=this._findNode(this._activeConnectorId);if(!s||!s.goals.find(l=>l.id===e))return;let{affected:i}=this._classifyCascade(e);i.length>0&&this._applyCascadeDisplay(i);let a=null;if(e.startsWith("credentials:"))a=await Ge(this._activeConnectorId);else if(e.startsWith("capability:")){for(let c of s._satisfiedWhenProbes??[])c.field&&(a=await be(this._activeConnectorId,c.field));let l=e.substring(11);a=await be(this._activeConnectorId,l.includes("number")?"number":l)}a?this._reconcile(a):(this._graph=await U(this.connectorId),this._adjacencyMap=this._buildAdjacencyMap(this._graph.edges)),this._selectedGoalId=null}_buildContentForGoal(e,s){return s.goals.find(i=>i.id===e)&&e===s.activeGoal?.id?s.activeGoal:null}render(){if(this._loading)return o`<div class="loading">Loading setup status...</div>`;if(this._error)return o`<div class="error">${this._error}</div>`;if(!this._graph)return u;let e=this._findNode(this._activeConnectorId);if(!e)return o`<div class="error">Connector not found in graph</div>`;let s=!!(this._selectedGoalId&&this._selectedGoalId!==e.activeGoal?.id),r=s?this._buildContentForGoal(this._selectedGoalId,e):e.activeGoal,i=s&&!r?e.goals.find(a=>a.id===this._selectedGoalId):null;return o`
      ${this._ancestorStack.map(a=>this._renderCollapsedRow(a))}
      <div class="active-panel">
        <div class="active-header">${this._activeConnectorId}</div>
        ${this._submitError?o`
          <div class="submit-error">
            <span>${this._submitError}</span>
            <button @click=${()=>{this._submitError=""}}>Dismiss</button>
          </div>
        `:u}
        <div class="goal-sidebar">
          ${this._renderGoalSidebar(e.goals)}
          <div class="content">
            ${this._submitting?o`<div class="submit-overlay"><div class="spinner"></div> Saving...</div>`:this._addingInstance?this._renderAddInstanceForm():i?this._renderSatisfiedSummary(i):this._renderActiveContent(r)}
          </div>
        </div>
      </div>
    `}};y.styles=f`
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

    .step-progress { display: flex; gap: 8px; margin-bottom: 16px; }
    .step-dot { width: 28px; height: 28px; border-radius: 50%; display: flex; align-items: center; justify-content: center; font-size: 12px; font-weight: 600; }
    .step-dot--active { background: var(--setup-accent, #2563eb); color: #fff; }
    .step-dot--done { background: var(--setup-success, #16a34a); color: #fff; }
    .step-dot--pending { background: var(--setup-bg-subtle, #f3f4f6); color: var(--setup-muted, #9ca3af); }
  `,d([p({attribute:"connector-id"})],y.prototype,"connectorId",2),d([v()],y.prototype,"_graph",2),d([v()],y.prototype,"_activeConnectorId",2),d([v()],y.prototype,"_ancestorStack",2),d([v()],y.prototype,"_selectedGoalId",2),d([v()],y.prototype,"_loading",2),d([v()],y.prototype,"_error",2),d([v()],y.prototype,"_submitError",2),d([v()],y.prototype,"_submitting",2),d([v()],y.prototype,"_addingInstance",2),y=d([g("setup-dependency-wizard")],y);export{y as SetupDependencyWizard};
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
