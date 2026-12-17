import React,{useState} from 'react'
import {createRoot} from 'react-dom/client'

type Entry={id:string,date:string,time:string,account:string,to:string,type:string,category:string,note:string,tags:string,currency:string,original:string,receipt:string,rate:string}
type Row={tx:Entry,price:string,cost:string}
type Book={version:number,rows:Row[],accounts:Record<string,string>,cats:string[]}
const currency=new Intl.NumberFormat('en-IN',{style:'currency',currency:'INR'})
const money=(v:number)=>currency.format(v)
const cents=(v:string)=>{
 if(!/^-?\d+(\.\d{1,2})?$/.test(v))throw Error("Use up to two decimals")
 return String(Math.round(Number(v)*100))
}
function Bars({totals}:{totals:Record<string,number>}){
 const max=Math.max(...Object.values(totals).map(Math.abs),1)
 return <>{Object.entries(totals).map(([k,v])=><div className="bar" key={k}><span>{k}</span><strong>{money(v)}</strong><div style={{width:Math.abs(v)*100/max+'%'}}/></div>)}</>
}
function reports(book:Book,filter:string,account:string,sort:string){
 const accounts=Object.keys(book.accounts)
 const query=filter.trim().toLowerCase()
 const list=book.rows.filter(({tx:t})=>(!account||[t.account,t.to].includes(account))&&(!query||[t.date,t.category,t.note,t.tags,t.type,t.account,t.to].join(' ').toLowerCase().includes(query)))
    .sort((a,b)=>sort==='Amount'?Number(b.price)-Number(a.price):sort==='Category'?a.tx.category.localeCompare(b.tx.category):((b.tx.date+b.tx.time).localeCompare(a.tx.date+a.tx.time))*(sort==='Newest'?1:-1))
 let income=0,spent=0
 const categories:Record<string,number>=Object.create(null),months:Record<string,number>=Object.create(null)
 for(const {tx:t,price,cost} of list){
    const amount=Number(price),fee=Number(cost)
    const expense=t.type==='Expense'?amount:t.type==='Refund'?-amount:fee
    const revenue=t.type==='Income'?amount:0
    const month=t.date.slice(0,7)
    const cat=fee?'Fees':t.category
    income+=revenue;spent+=expense
    if(expense)categories[cat]=(categories[cat]||0)+expense
    months[month]=(months[month]||0)+revenue-expense
 }
 const history:Record<string,number>={}
 if(account){
    let current=Number(book.accounts[account])
    for(const r of [...book.rows].sort((a,b)=>b.tx.date.localeCompare(a.tx.date))){
        const t=r.tx,month=t.date.slice(0,7)
        history[month]??=current
        if(t.account===account)current-=(['Expense','Transfer'].includes(t.type)?-1:1)*Number(r.price)-Number(r.cost)
        if(t.to===account)current-=Number(r.price)
    }
 }
 return {accounts,list,income,spent,categories,months,history}
}
function App(){
 const [book,setBook]=useState<Book|null>(null),[token,setToken]=useState(''),[code,setCode]=useState(''),[error,setError]=useState('')
 const [filter,search]=useState(''),[account,select]=useState(''),[sort,order]=useState('Newest'),[picked,pick]=useState<string[]>([])
 const [limit,show]=useState(500)
 const [draft,edit]=useState<Row|null>(null), [pending,busy]=useState(false)
 async function request(path:string,content?:object,auth=token){
    const res=await fetch('/'+path,{method:'POST',headers:{'X-Code':path==='pair'?code:'','Authorization':'Bearer '+auth,'Content-Type':'application/json'},body:content&&JSON.stringify(content)})
    if(!res.ok) throw Error(res.status===409?'Invalid entry or stale data. Reload before editing.':'Pairing failed or session expired. Check the phone.')
    return ['csv','xlsx'].includes(path)?res.blob():res.json()
 }
 async function run(fn:()=>Promise<void>){
    if(pending)return
    busy(true);setError('')
    try{await fn()}catch(e){setError(String(e))}finally{busy(false)}
 }
 async function reload(){
    const key=token||await request('pair')
    setToken(key);setBook(await request('book',undefined,key));edit(null);pick([])
 }
 async function change(update:object){
    setBook(await request('change',{...update,version:book?.version}));edit(null);pick([])
 }
 const query=React.useDeferredValue(filter)
 const report=React.useMemo(()=>book&&reports(book,query,account,sort),[book,query,account,sort])
 const head=<header><b><i>P</i> Paisa</b><span>Connected workspace</span><small>Private session</small></header>
 const alert=error&&<p role="alert">{error}</p>
 if(!book)return <>{head}<form className="pair" onSubmit={e=>{e.preventDefault();run(reload)}}>
 <small>CONNECT YOUR PHONE</small><h1>Pair with Paisa</h1><p>In Paisa, tap More → Connect a computer. Check the certificate fingerprint, then enter your one-time code.</p>
 <input aria-label="Pairing code" value={code} onChange={e=>setCode(e.target.value)} placeholder="8-digit code" required pattern="[0-9]{8}"/>
 <button disabled={pending}>Connect</button>{alert}</form></>
 const {accounts,list,income,spent,categories,months,history}=report!
 function add(){
    const d=new Date()
    edit({price:'',cost:'0',tx:{id:'',date:new Date(d.getTime()-d.getTimezoneOffset()*60000).toISOString().slice(0,10),time:d.toTimeString().slice(0,5),account:accounts[0],to:'',type:'Expense',category:book!.cats[0],note:'',tags:'',currency:'INR',original:'',rate:'1',receipt:''}})
 }
 const t=draft?.tx
 function patch(key:string,v:string){if(draft)edit({...draft,tx:{...draft.tx,[key]:v}})}
 return <>{head}<main>
 <div className="top"><h1>Transactions</h1><button className="light" onClick={()=>run(reload)}>Reload</button>
 <button className="light" onClick={()=>run(async()=>{const a=document.createElement('a');a.href=URL.createObjectURL(await request('xlsx'));a.download='Paisa.xlsx';a.click();setTimeout(()=>URL.revokeObjectURL(a.href),5000)})}>Export Excel</button>
 <button onClick={add}>＋ New entry</button></div>
 {alert}
 <section className="hero">{[['Income',income],['Expenses',spent],['Balance',income-spent]].map(([k,n])=><div key={k}>{k}<b>{money(+n)}</b></div>)}</section>
 <div className="grid"><section><div className="top"><input aria-label="Search transactions" placeholder="Search accounts, notes, tags…" value={filter} onChange={e=>search(e.target.value)}/>
 <select value={account} onChange={e=>select(e.target.value)}><option value="">All accounts</option>{accounts.map(k=><option key={k}>{k}</option>)}</select>
 <select value={sort} onChange={e=>order(e.target.value)}>{['Newest','Oldest','Amount','Category'].map(k=><option key={k}>{k}</option>)}</select>
 {picked.length>0&&<button onClick={()=>confirm('Delete '+picked.length+' entries?')&&run(()=>change({delete:picked}))}>Delete {picked.length}</button>}</div>
 <table><thead><tr><th></th><th>Date</th><th>Description</th><th>Account</th><th>Amount</th></tr></thead>
 <tbody>{list.slice(0,limit).map(r=><tr key={r.tx.id}>
 <td><input type="checkbox" aria-label="Select" checked={picked.includes(r.tx.id)} onChange={e=>pick(e.target.checked?[...picked,r.tx.id]:picked.filter(k=>k!==r.tx.id))}/></td>
 <td>{r.tx.date}</td><td><button className="link" onClick={()=>edit(r)}>{r.tx.note||r.tx.category||r.tx.type}</button><small>{r.tx.type} · {r.tx.category} {r.tx.tags}</small></td>
 <td>{r.tx.account}{r.tx.to&&' → '+r.tx.to}</td><td>{money(+r.price)}</td></tr>)}</tbody></table>
 <p>{list.length} entries</p>{list.length>limit&&<button onClick={()=>show(limit+500)}>Show more</button>}</section>
 <aside>{account&&<section><h3>{account} · month end</h3><Bars totals={Object.fromEntries(Object.entries(history).slice(0,6).reverse())}/></section>}<section><h3>Spending by category</h3><Bars totals={categories}/></section>
 <section><h3>Monthly cash flow</h3><Bars totals={Object.fromEntries(Object.entries(months).sort().slice(-6))}/></section>
 <section><h3>Account balances</h3><Bars totals={Object.fromEntries(Object.entries(book.accounts).map(([k,n])=>[k,+n]))}/></section></aside></div>
 {draft&&t&&<div className="overlay"><form onSubmit={e=>{e.preventDefault();run(()=>change({entry:{...t,to:t.type==='Transfer'?t.to:'',amount:cents(draft.price),fee:t.type==='Transfer'?cents(draft.cost):'0',original:t.currency==='INR'?draft.price:t.original}}))}}>
 <h2>{t.id?'Edit entry':'New entry'}</h2>
 {Object.entries({type:['Expense','Income','Transfer','Adjustment','Refund'],account:accounts,...(t.type==='Transfer'?{to:accounts}:{category:book.cats})}).map(([k,opts])=>
 <label key={k}>{k}<select required value={t[k as keyof Entry]} onChange={e=>patch(k,e.target.value)}><option value="">Choose</option>{opts.map(v=><option key={v}>{v}</option>)}</select></label>)}
 <label>Amount · INR<input disabled={t.currency!=='INR'} required value={draft.price} onChange={e=>edit({...draft,price:e.target.value})}/></label>
 {t.type==='Transfer'&&<label>Fee<input value={draft.cost} onChange={e=>edit({...draft,cost:e.target.value})}/></label>}
 {(['date','note','tags'] as const).map(k=><label key={k}>{k}<input type={k==='date'?'date':'text'} required={k==='date'} value={t[k]} onChange={e=>patch(k,e.target.value)}/></label>)}
 {alert}<button type="button" className="light" onClick={()=>edit(null)}>Cancel</button> <button disabled={pending}>Save entry</button>
 </form></div>}
 </main></>
}
createRoot(document.getElementById('root')!).render(<App/>)
