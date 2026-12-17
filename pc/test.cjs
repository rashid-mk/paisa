const {JSDOM}=require('jsdom')
const assert=require('node:assert/strict')
const {readFileSync}=require('node:fs')
const dir='../app/src/main/assets/'
const dom=new JSDOM(readFileSync(dir+'index.html','utf8'),{url:'https://192.168.1.1:8443/',runScripts:'outside-only'})
const w=dom.window,d=w.document
const rows=[{tx:{account:'Cash',note:'Lunch',type:'Expense',date:'2026-01-02',time:'12:00',id:'xyz',currency:'INR',category:'Food',to:'',tags:''},price:'250',cost:'0'}]
let changes=0
w.fetch=async (url,opts)=>{
 if(url==='/pair')return {ok:opts.headers['X-Code']==='12345678',json:()=> 'opaque'}
 assert.equal(opts.headers.Authorization,'Bearer opaque')
 if(url==='/change'){
  const obj=JSON.parse(opts.body)
  assert.equal(obj.version,1)
  if(obj.entry)assert.equal(obj.entry.amount,'25000')
  else {assert.deepEqual(obj.delete,['xyz']);rows.length=0}
  changes++
 }
 return {ok:true,json:()=>({version:1,accounts:{Cash:'1000'},cats:['Food'],rows})}
}
const wait=()=>new Promise(resolve=>setTimeout(resolve,100))
async function test(){
 w.eval(readFileSync('../app/build/generated/pcAssets/app.js','utf8'))
 await wait()
 const input=d.querySelector('input')
 async function pair(val){
  Object.getOwnPropertyDescriptor(w.HTMLInputElement.prototype,'value').set.call(input,val)
  input.dispatchEvent(new w.Event('input',{bubbles:true}))
  await wait()
  d.querySelector('button').click()
  await wait()
 }
 await pair('87654321')
 assert.match(d.body.textContent,/Pairing failed/)
 await pair('12345678')
 assert.match(d.body.textContent,/Lunch/)
 d.querySelector('.link').click()
 await wait()
 d.querySelector('.overlay form').dispatchEvent(new w.Event('submit',{bubbles:true,cancelable:true}))
 await wait()
 assert.equal(changes,1)
 w.confirm=()=>true
 d.querySelector('[type=checkbox]').click()
 await wait()
 Array.from(d.querySelectorAll('button')).find(b=>b.textContent.includes('Delete')).click()
 await wait()
 assert.equal(changes,2)
 assert.equal(d.querySelectorAll('tbody tr').length,0)
 console.log('PC DOM: rejected code, paired, rendered, edited, bulk deleted')
 w.close()
}
test().catch(e=>{console.error(e);process.exitCode=1;w.close()})
