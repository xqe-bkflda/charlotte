package com.charlotte.android;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 每个平台的「直接调 API」配方。
 *
 * <p>核心思路（不再解析 DOM、不再让用户开浏览器）：
 * 平台网页里已经把签名/鉴权装好了（快手的 rebornClient、小红书的 axios 实例、
 * 小黑盒的 hkey+RND16），我们在 WebView 里加载该平台的页面，然后用
 * evaluateJavascript 调它自己的请求客户端，让它自己算签名、自己发请求，
 * 我们只把返回的 JSON 取回来。
 *
 * <p>每个平台四样东西：
 * <ol>
 *   <li>{@code page} —— 只需要加载到哪个页面（域名对就行，不用是搜索页）</li>
 *   <li>{@code boot} —— 拿到签名客户端并暴露到 window.__qs 的引导脚本</li>
 *   <li>{@code call} —— 用那个客户端真正发搜索请求的脚本</li>
 *   <li>{@code parse} —— 把原始 JSON 转成 Hit 列表</li>
 * </ol>
 */
public final class WebExtract {

    private static final Map<String, String> PAGE = new HashMap<String, String>();
    private static final Map<String, String> BOOT = new HashMap<String, String>();
    private static final Map<String, String> CALL = new HashMap<String, String>();

    static {
        // ═══════════ 抖音 ═══════════
        // 同一 URL 有两种渲染，**完全取决于 UA**（实测，见 FINDINGS 第八轮）：
        //   桌面 UA → 完整卡片 a.userInfo → p.name + div.accountInfo + p.signature（10 条 href）
        //   移动 UA → Lynx 纯文本，body 只有 354 字符、a[href*="/user/"] === 0
        //            行序「昵称 ⏎ 粉丝：1.4万 ⏎ 抖音号：22217051595」
        // 所以这里**统一用桌面 UA**，同时保留 Lynx 纯文本兜底（万一 UA 又被改回去）。
        PAGE.put("douyin",
            "https://so.douyin.com/s?keyword={kw}&query_correct_type=1"
          + "&traffic_source=CS1111&original_source=12&in_tfs=XM&in_ogs=6"
          + "&search_entrance=xiaomi&enter_method=switch_tab&app_theme=light&pd=user");
        // 页面会自己追加 innerWidth/innerHeight 并 reload 一次（abnormal_wh）。
        // reload 会清掉 JS 上下文，所以 BOOT 必须等 reload 结束、结果稳定再放行。
        BOOT.put("douyin",
            "(function(){"
          + " window.__qdy=(window.__qdy||0)+1;"
          + " if(window.__qdy<2) return false;"                       // 第一趟让它 reload
          + " var n=document.querySelectorAll('a[href*=\"/user/\"]').length;"
          + " var t=document.body.innerText||'';"
          + " if(n>=3) return true;"                                    // 桌面卡片已出
          + " if(/抖音号[：:]/.test(t) && /粉丝[：:]/.test(t)) return true;"  // Lynx 纯文本已出
          + " if(/搜索结果为空|没有更多|暂时没有/.test(t)) return true;"
          + " return false; })()");
        CALL.put("douyin",
            "(function(){"
          + " var out=[],seen={};"
          // ── 路线 A：桌面卡片 a[href*="/user/"]
          + " var as=document.querySelectorAll('a[href*=\"/user/\"]');"
          + " for(var i=0;i<as.length;i++){"
          + "  var a=as[i]; var h=a.href||'';"
          + "  var m=h.match(/\\/user\\/([A-Za-z0-9_-]+)/); if(!m) continue;"
          + "  var name='';"
          + "  var nm=a.querySelector('p[class*=\"name\"],span[class*=\"name\"]');"
          + "  if(nm) name=(nm.innerText||'').trim();"
          + "  if(!name){ name=(a.innerText||'').split('\\n')[0].trim(); }"
          + "  if(!name||seen[name]) continue; seen[name]=1;"
          + "  var handle='',meta='',desc='';"
          + "  var acc=a.querySelector('div[class*=\"accountInfo\"],span[class*=\"accountInfo\"]');"
          + "  if(acc){"
          // accountInfo 的三个 span 之间只有分隔符，innerText 会连成
          // 「抖音号: 22217051595 6.6万获赞 1.4万粉丝」，所以逐 span 取值，
          // 不要整块 regex（会把 抖音号 和 获赞 的数字粘一起）。
          + "   var sps=acc.querySelectorAll('span');"
          + "   for(var q=0;q<sps.length;q++){ var st=(sps[q].innerText||'').trim();"
          + "    if(!st) continue;"
          + "    var hm=st.match(/抖音号[:：]\\s*([A-Za-z0-9_.-]+)/);"
          + "    if(hm){ handle=hm[1]; continue; }"
          + "    var zm=st.match(/^([0-9.]+[万亿]?)\\s*获赞$/);"
          + "    if(zm){ meta+=(meta?' · ':'')+'获赞 '+zm[1]; continue; }"
          + "    var fm=st.match(/^([0-9.]+[万亿]?)\\s*粉丝$/);"
          + "    if(fm){ meta+=(meta?' · ':'')+'粉丝 '+fm[1]; continue; } }"
          + "   if(!handle||!meta){"
          + "    var at=(acc.innerText||'');"
          + "    if(!handle){ var h2=at.match(/抖音号[:：]\\s*([A-Za-z0-9_.-]+)/); if(h2) handle=h2[1]; }"
          + "    if(!meta){ var z2=at.match(/([0-9.]+[万亿]?)\\s*获赞/);"
          + "     var f2=at.match(/([0-9.]+[万亿]?)\\s*粉丝/);"
          + "     if(z2) meta+='获赞 '+z2[1];"
          + "     if(f2) meta+=(meta?' · ':'')+'粉丝 '+f2[1]; } } }"
          + "  var sg=a.querySelector('p[class*=\"signature\"]');"
          + "  if(sg) desc=(sg.innerText||'').trim();"
          + "  out.push({n:name,h:handle,m:meta,d:desc.slice(0,80),u:h,a:''});"
          + "  if(out.length>=30) break; }"
          // ── 路线 B：Lynx 纯文本兜底（无 href，按「昵称 ⏎ 粉丝：N ⏎ 抖音号：X」三行一组切）
          + " if(out.length===0){"
          + "  var body=document.body.innerText||'';"
          + "  var lines=body.split('\\n').map(function(s){return s.trim();})"
          + "   .filter(function(s){return s.length>0;});"
          + "  var JUNK={'综合':1,'AI搜索':1,'图片':1,'视频':1,'直播':1,'用户':1,'更多搜索结果':1,"
          + "   '使用前必读':1,'登录账号':1,'相关搜索':1,'搜索':1};"
          + "  for(var k=0;k<lines.length;k++){"
          + "   var name=lines[k];"
          + "   if(!name||JUNK[name]||seen[name]||name.length>30) continue;"
          + "   var fans=lines[k+1]||'', dou=lines[k+2]||'';"
          + "   if(!/^粉丝[：:]/.test(fans)) continue;"
          + "   if(!/^抖音号[：:]/.test(dou)) continue;"
          + "   seen[name]=1;"
          + "   out.push({n:name,h:dou.replace(/^抖音号[：:]\\s*/,''),"
          + "    m:fans.replace(/\\s+/g,''),d:'',u:'',a:''});"
          + "   k+=2;"
          + "   if(out.length>=30) break; }"
          + " }"
          + " window.QuanSo.deliver(JSON.stringify({users:out,"
          + " diag:{anchors:as.length,bodyLen:(document.body.innerText||'').length,"
          + "  route:(as.length>0?'dom':'lynx')}}));"
          + "})()");

        // ═══════════ 小黑盒 ═══════════
        // 页面把用户列表画成纯文本，**没有任何用户链接**（userLinks=0）。
        // 行锚点：「昵称 ⏎ Lv.N ⏎ 粉丝N[·内容N] ⏎ 关注」
        PAGE.put("heybox", "https://www.xiaoheihe.cn/app/search/list?q={kw}&search_type=user");
        // 等「Lv.N」行真的出现（小黑盒用户卡的锚点）。旧版无脑 return true，
        // 页面刚开只有导航就抓 → 恒空，这就是用户说的「刚刚看不到，现在又看到了」。
        BOOT.put("heybox",
            "(function(){"
          + " var lines=(document.body.innerText||'').split('\\n');"
          + " var lv=0;"
          + " for(var i=0;i<lines.length;i++){"
          + "  if(/^Lv\\.\\d+$/.test(lines[i].trim())) lv++; }"
          + " if(lv>=2) return true;"
          + " var body=document.body.innerText||'';"
          + " if(/没有找到|暂无|未找到/.test(body)) return true;"
          + " window.__qhb=(window.__qhb||0)+1;"
          + " return window.__qhb>20; })()");
        CALL.put("heybox",
            "(function(){"
          + " var body=(document.body.innerText||'');"
          + " var lines=body.split('\\n').map(function(s){return s.trim();}).filter(function(s){return s.length>0;});"
          + " var out=[],seen={};"
          + " var JUNK={'首页':1,'社区':1,'小黑盒加速器':1,'黑盒语音':1,'黑盒工坊':1,'开放平台':1,"
          + "  '加入我们':1,'登录':1,'综合':1,'内容':1,'游戏':1,'小程序':1,'用户':1,'话题':1,'商品':1,"
          + "  '关注':1,'已关注':1,'下载':1,'搜索':1,'更多':1};"
          + " for(var i=0;i<lines.length-1;i++){"
          + "  if(!/^Lv\\.\\d+$/.test(lines[i+1])) continue;"
          + "  var name=lines[i];"
          + "  if(!name||JUNK[name]||seen[name]) continue;"
          + "  seen[name]=1;"
          + "  var meta=lines[i+2]||''; if(!/粉丝/.test(meta)) meta='';"
          + "  out.push({n:name,h:'',m:meta,d:'',u:'',a:''});"
          + "  if(out.length>=30) break; }"
          + " window.QuanSo.deliver(JSON.stringify({users:out,"
          + " diag:{lines:lines.length}}));"
          + "})()");

        // ═══════════ 微博 ═══════════
        // s.weibo.com/user?q= 免登录出 20 条。裸 curl 会落到 Sina Visitor System，
        // 必须走 WebView。卡片 class=card-user-b
        PAGE.put("weibo", "https://s.weibo.com/user?q={kw}");
        // 等卡片真的画出来再放行（旧版无脑 return true，页签刚开就抓 → 恒空）
        BOOT.put("weibo",
            "(function(){"
          + " var n=document.querySelectorAll('.card-user-b,[class*=\"card-user-b\"]').length;"
          + " if(n>0) return true;"
          + " var body=document.body.innerText||'';"
          + " if(/没有找到|未找到|抱歉/.test(body)) return true;"
          + " window.__qwb=(window.__qwb||0)+1;"
          + " return window.__qwb>18; })()");
        CALL.put("weibo",
            "(function(){"
          + " var out=[],seen={};"
          + " var cards=document.querySelectorAll('.card-user-b, [class*=\"card-user-b\"]');"
          + " for(var i=0;i<cards.length;i++){"
          + "  var e=cards[i]; var t=e.innerText||'';"
          + "  var lines=t.split('\\n').map(function(s){return s.trim();}).filter(function(s){return s.length>0;});"
          + "  var name=lines[0]||''; if(!name||seen[name]) continue; seen[name]=1;"
          + "  var a=e.querySelector('a[href*=\"weibo.com/u/\"]');"
          + "  var fans='',verify='';"
          + "  for(var j=1;j<lines.length;j++){ var s2=lines[j];"
          + "   var fm=s2.match(/粉丝[:：]\\s*([0-9.万亿]+)/);"
          + "   if(fm && !fans) fans='粉丝 '+fm[1];"
          + "   if((/博主|认证/.test(s2)) && !verify) verify=s2; }"
          + "  out.push({n:name,h:'',m:fans,d:verify,u:a?a.href:'',a:''});"
          + "  if(out.length>=20) break; }"
          + " window.QuanSo.deliver(JSON.stringify({users:out,"
          + " diag:{cards:cards.length}}));"
          + "})()");

        // ═══════════ 豆瓣 ═══════════
        // search?cat=1005 是「成员」（真人账号）搜索；cat=1065 是「人物」（演员/导演条目），
        // 别搞混 —— 1005 才是昵称搜索。
        // 正常页面：div.result × 20，文本「昵称 ⏎ N人关注[/地区] ⏎ 简介」，
        // 链接是 link2 跳转，真实地址在 url= 参数里。
        //
        // **风控（实测第八轮）**：高频/无 Cookie 时会落到 sec.douban.com 拦截页，
        // 整页只有一句提示 + 一个「继续访问」链接，不点进去拿不到任何 result。
        // 点一次就恢复。所以 BOOT 必须识别并点它。
        PAGE.put("douban", "https://www.douban.com/search?cat=1005&q={kw}");
        BOOT.put("douban",
            "(function(){"
          + " var body=document.body.innerText||'';"
          + " if(document.querySelectorAll('div.result,.result').length>0) return true;"
          // 风控拦截页（实测）：302 到
          //   https://sec.douban.com/c?r=<原地址>&_s=<token>&a=0
          // 整页只有「请点击下方按钮继续浏览或登录使用豆瓣」+ <button>点我继续浏览</button>。
          // 点完它会 302 回原地址，**必须等那一次跳转完成**才有 result。
          + " var blocked = /sec\\.douban/.test(location.href)"
          + "   || /请点击下方按钮|点我继续浏览|异常请求|检测到有异常/.test(body);"
          + " if(blocked){"
          + "  window.__qdb=(window.__qdb||0)+1;"
          + "  if(window.__qdb>30) return true;"          // 实在过不去才放行（外层会重试）
          + "  var T=document.querySelectorAll('button,a,div,span,input');"
          + "  for(var i=0;i<T.length;i++){ var e=T[i];"
          + "   var t=(e.textContent||'').trim();"
          + "   if(t!=='点我继续浏览'&&t!=='继续浏览'&&t!=='点我继续'&&t!=='继续访问'"
          + "      &&t!=='我已知晓'&&t!=='继续') continue;"
          + "   var r=e.getBoundingClientRect();"
          + "   if(r.width<=0||r.height<=0) continue;"
          // 每 5 次才点一下，给点击后的跳转留出时间，别把按钮点废
          + "   if(window.__qdb%5===0){"
          + "    try{ e.click(); }catch(x){}"
          + "    try{ var ev=new MouseEvent('click',{bubbles:true,"
          + "      clientX:r.x+r.width/2,clientY:r.y+r.height/2});"
          + "      e.dispatchEvent(ev); if(e.parentElement) e.parentElement.dispatchEvent(ev); }catch(x){}"
          + "    var f=document.querySelector('form'); if(f){ try{ f.submit(); }catch(x){} } }"
          + "   return false; }"
          // 没找到按钮：每 6 拍从 r= 参数直接跳回原地址重来
          + "  if(window.__qdb%6===0){"
          + "   var m=location.href.match(/[?&]r=([^&]+)/);"
          + "   if(m){ try{ location.href=decodeURIComponent(m[1]); return false; }catch(x){} } }"
          + "  return false; }"
          + " if(/没有找到|暂无|没有搜索到/.test(body)) return true;"
          // 空壳阶段（只有导航、还没渲染结果区）继续等
          + " if(document.querySelectorAll('div.result,.result').length>0) return true;"
          + " if(body.length>800) return true;"
          + " return false; })()");
        CALL.put("douban",
            "(function(){"
          + " var out=[],seen={};"
          + " var rs=document.querySelectorAll('div.result, .result');"
          + " for(var i=0;i<rs.length;i++){"
          + "  var e=rs[i]; var t=e.innerText||'';"
          + "  if(t.indexOf('人关注')<0) continue;"
          + "  var lines=t.split('\\n').map(function(s){return s.trim();})"
          + "   .filter(function(s){return s.length>0;});"
          + "  var name=lines[0]||''; if(!name) continue;"
          + "  var key=name+'|'+(lines[1]||''); if(seen[key]) continue; seen[key]=1;"
          + "  var a=e.querySelector('a[href]'); var href=a?a.href:'';"
          + "  var real=''; var m=href.match(/[?&]url=([^&]+)/);"
          + "  if(m){ try{ real=decodeURIComponent(m[1]); }catch(x){ real=m[1]; } } else real=href;"
          + "  var meta='',desc='';"
          + "  for(var j=1;j<lines.length;j++){ var s2=lines[j];"
          + "   if(/人关注/.test(s2)){ if(!meta) meta=s2; continue; }"
          + "   if(!desc) desc=s2; }"
          + "  out.push({n:name,h:'',m:meta,d:desc,u:real,a:''});"
          + "  if(out.length>=20) break; }"
          + " window.QuanSo.deliver(JSON.stringify({users:out,"
          + " diag:{results:rs.length,blocked:/异常请求|sec\\.douban/.test(document.body.innerText||'')?1:0}}));"
          + "})()");

        // ═══════════ 森空岛（鹰角）═══════════
        // cate=2 就是「用户」tab，可直接拼进 URL（点 tab 后地址栏也会变成 cate=2）。
        // 文本：「昵称 ⏎ 签名或"停泊信息尚未录入" ⏎ N粉丝 ⏎ 关注」
        PAGE.put("skland", "https://www.skland.com/search?keyword={kw}&cate=2");
        BOOT.put("skland",
            "(function(){"
          + " var body=document.body.innerText||'';"
          // 必须等用户行真正画出来（至少 3 个「N粉丝」行），不能只匹配到一两个就放行
          + " var m=body.match(/[0-9.万]+粉丝/g);"
          + " if(m && m.length>=3) return true;"
          + " var T=document.querySelectorAll('*');"
          + " for(var i=0;i<T.length;i++){ var e=T[i];"
          + "  if(e.children.length===0 && (e.textContent||'').trim()==='用户'){"
          + "   var r=e.getBoundingClientRect();"
          + "   if(r.width>0&&r.height>0){ try{ e.click(); }catch(x){} return true; } } }"
          // 找不到 tab 就继续等（旧版这里 return true，页面刚开 33 字节时直接放行 → 空结果）
          + " window.__qsk=(window.__qsk||0)+1;"
          + " return window.__qsk>20; })()");
        CALL.put("skland",
            "(function(){"
          + " var body=(document.body.innerText||'');"
          + " var lines=body.split('\\n').map(function(s){return s.trim();})"
          + "  .filter(function(s){return s.length>0;});"
          + " var out=[],seen={};"
          + " var JUNK={'登录':1,'明日方舟':1,'来自星尘':1,'明日方舟：终末地':1,'泡姆泡姆':1,'开拓芯':1,"
          + "  '纳斯特港':1,'综合':1,'攻略':1,'用户':1,'话题':1,'最热':1,'最新':1,'搜索':1,"
          + "  '历史记录':1,'清空':1,'热门搜索':1,'关注':1,'已关注':1,'作品发布':1,"
          + "  '发图文':1,'发图集':1,'发视频':1,'草稿箱':1,'停泊信息尚未录入':1};"
          // 真实行序：昵称 ⏎ 签名 ⏎ N粉丝 ⏎ 关注   —— 锚点是「N粉丝」这一行，
          // 昵称在它前面第 2 行、签名在第 1 行（旧版错取成「停泊信息尚未录入」）。
          + " for(var i=2;i<lines.length;i++){"
          + "  var fans=lines[i];"
          + "  if(!/^[0-9.万]+粉丝$/.test(fans)) continue;"
          + "  if(lines[i+1]!=='关注'&&lines[i+1]!=='已关注') continue;"
          + "  var name=lines[i-2], desc=lines[i-1];"
          + "  if(!name||JUNK[name]||seen[name]) continue;"
          + "  if(/粉丝$/.test(name)) continue;"
          + "  seen[name]=1;"
          + "  if(JUNK[desc]||desc===name) desc='';"
          + "  out.push({n:name,h:'',m:fans,d:desc,u:'',a:''});"
          + "  if(out.length>=20) break; }"
          + " window.QuanSo.deliver(JSON.stringify({users:out,"
          + " diag:{lines:lines.length}}));"
          + "})()");

        // ═══════════ 库街区（库洛）═══════════
        // q= 参数（不是 keyword），默认 tab 是「综合」，必须点「用户」。
        // 文本：「昵称 ⏎ 签名或"这个人很懒，还没有签名。" ⏎ 关注」
        PAGE.put("kuro", "https://www.kurobbs.com/mc/search?q={kw}");
        BOOT.put("kuro",
            "(function(){"
          // 默认停在「综合」tab（内容流），必须点到「用户」。
          // 选中态 class 里带 active；实测点击后 4 秒才出新列表。
          + " window.__qkr=(window.__qkr||0)+1;"
          + " var T=document.querySelectorAll('*'), tab=null;"
          + " for(var i=0;i<T.length;i++){ var e=T[i];"
          + "  if(e.children.length!==0) continue;"
          + "  if((e.textContent||'').trim()!=='用户') continue;"
          + "  var r=e.getBoundingClientRect();"
          + "  if(r.width>0&&r.height>0&&r.y<300){ tab=e; break; } }"
          + " if(tab){"
          + "  if(String(tab.className||'').indexOf('active')>=0) return true;"
          + "  if(window.__qkr>4) return false;"      // 给点击后一点时间，别连续狂点
          + "  try{ tab.click(); }catch(x){}"
          + "  try{ var rr=tab.getBoundingClientRect();"
          + "   var ev=new MouseEvent('click',{bubbles:true,clientX:rr.x+rr.width/2,clientY:rr.y+rr.height/2});"
          + "   tab.dispatchEvent(ev); if(tab.parentElement) tab.parentElement.dispatchEvent(ev); }catch(x){}"
          + "  return false; }"
          // 没找到 tab：等页面画完（旧版这里 body.length>600 就放行，结果抓到的是内容流）
          + " return window.__qkr>20; })()");
        CALL.put("kuro",
            "(function(){"
          + " var body=(document.body.innerText||'');"
          + " var lines=body.split('\\n').map(function(s){return s.trim();})"
          + "  .filter(function(s){return s.length>0;});"
          + " var out=[],seen={};"
          + " var JUNK={'战双帕弥什':1,'鸣潮':1,'莉莉':1,'发布':1,'综合':1,'攻略':1,'同人':1,'用户':1,"
          + "  '话题':1,'Wiki':1,'相关':1,'关注':1,'已关注':1,'点击加载更多':1,'推荐搜索':1,"
          + "  '用户协议':1,'隐私协议':1,'儿童协议':1,'了解我们':1,'关于我们':1,'联系库洛':1,'加入库洛':1};"
          // 用户列表的行序是「昵称 ⏎ 签名 ⏎ 关注」，**没有粉丝数**（第八轮实测）。
          // 旧版死等「N粉丝」行 → 一条都匹配不到。
          + " for(var i=1;i<lines.length-1;i++){"
          + "  var next=lines[i+1];"
          + "  if(next!=='关注'&&next!=='已关注') continue;"
          + "  var name=lines[i-1];"
          + "  if(!name||JUNK[name]||seen[name]||name.length>26) continue;"
          + "  if(/关注$|粉丝$|^搜索/.test(name)) continue;"
          + "  seen[name]=1;"
          + "  var desc=lines[i];"
          + "  if(desc===name||/很懒|还没有签名|^关注$/.test(desc)) desc='';"
          + "  out.push({n:name,h:'',m:'',d:desc,u:'',a:''});"
          + "  if(out.length>=20) break; }"
          + " window.QuanSo.deliver(JSON.stringify({users:out,"
          + " diag:{lines:lines.length}}));"
          + "})()");

        // ═══════════ 腾讯视频 ═══════════
        // v.qq.com/x/search/?q= 默认停在「全部」，用户卡片混在视频里。
        // 必须点「用户」tab（点击后 class 变 filter-item--selected__text、文字变白），
        // 再抓 div.row 里含「粉丝」的卡片。
        // 卡片无 href，用户 id 在 dt-params 的 cp_id=... 里。
        PAGE.put("qqlive", "https://v.qq.com/x/search/?q={kw}");
        BOOT.put("qqlive",
            "(function(){"
          + " window.__qqv=(window.__qqv||0)+1;"
          + " function findTab(){"
          + "  var T=document.querySelectorAll('*');"
          + "  for(var i=0;i<T.length;i++){ var e=T[i];"
          + "   if(e.children.length!==0) continue;"
          + "   if((e.textContent||'').trim()!=='\\u7528\\u6237') continue;"
          + "   var r=e.getBoundingClientRect();"
          + "   if(r.width>0&&r.height>0) return e; }"
          + "  return null; }"
          + " var e=findTab();"
          + " if(!e){"
          // 页面 6 秒还没画出 tab：大概率是首屏没渲染（偶发风控/网络），reload 一次重来
          + "  if(window.__qqv===10||window.__qqv===22){ try{ location.reload(); }catch(x){} }"
          + "  return window.__qqv>40; }"
          + " var cls=String(e.className||'');"
          + " var col=''; try{ col=getComputedStyle(e).color; }catch(x){}"
          // 选中态：class 变 filter-item--selected__text / 字色 rgb(255,255,255) / font-weight 500
          + " var sel = cls.indexOf('selected')>=0 || col==='rgb(255, 255, 255)';"
          + " if(sel) return true;"
          + " if(window.__qqv>40) return true;"      // 实在点不动就放行，让 CALL 带诊断回来
          + " try{ e.click(); }catch(x){}"
          + " try{ var r2=e.getBoundingClientRect();"
          + "  var ev=new MouseEvent('click',{bubbles:true,clientX:r2.x+r2.width/2,clientY:r2.y+r2.height/2});"
          + "  e.dispatchEvent(ev); if(e.parentElement) e.parentElement.dispatchEvent(ev); }catch(x){}"
          + " return false; })()");
        CALL.put("qqlive",
            "(function(){"
          + " var out=[],seen={};"
          + " var cands=document.querySelectorAll('div.row, div[class*=\"row\"]');"
          + " for(var i=0;i<cands.length;i++){"
          + "  var e=cands[i]; var t=e.innerText||'';"
          + "  if(!/[0-9.万]+粉丝/.test(t) || t.length>300) continue;"
          + "  var dp='';"
          + "  var h=e.querySelector('[dt-params]');"
          + "  if(h) dp=h.getAttribute('dt-params')||'';"
          + "  if(!dp && e.getAttribute) dp=e.getAttribute('dt-params')||'';"
          + "  var cm=(dp||'').match(/cp_id=(\\d+)/);"
          + "  var nm=(dp||'').match(/cp_name=([^&]+)/);"
          + "  var lines=t.replace(/\\u200b/g,'').split('\\n').map(function(s){return s.trim();})"
          + "    .filter(function(s){return s.length>0;});"
          + "  var name=lines[0]||'';"
          + "  if(nm){ try{ var dn=decodeURIComponent(nm[1]); if(dn) name=dn; }catch(x){} }"
          + "  if(!name||seen[name]) continue; seen[name]=1;"
          + "  var meta='',desc='';"
          + "  for(var j=1;j<lines.length;j++){ var s2=lines[j];"
          + "   if(/^关注$|^已关注$/.test(s2)) continue;"
          + "   if(/粉丝/.test(s2)){ if(!meta) meta=s2.replace(/\\s+/g,''); continue; }"
          + "   if(!desc) desc=s2; }"
          // 卡片行序可能是「昵称 ⏎ 9452粉丝 ⏎ 关注」也可能只有「昵称 ⏎ 关注」，
          // 拿不到就从整块文本里正则兜一次
          + "  if(!meta){ var mm=t.replace(/\\s+/g,' ').match(/([0-9.万]+)\\s*(粉丝|赞)/);"
          + "   if(mm) meta=mm[0]; }"
          + "  var url=cm?('https://v.qq.com/x/celebrity/'+cm[1]):'';"
          + "  out.push({n:name,h:'',m:meta,d:desc,u:url,a:''});"
          + "  if(out.length>=20) break; }"
          + " window.QuanSo.deliver(JSON.stringify({users:out,"
          + " diag:{cands:cands.length,usersTab:(function(){var T=document.querySelectorAll('*');for(var k=0;k<T.length;k++){var q=T[k];if(q.children.length===0&&(q.textContent||'').trim()==='\\u7528\\u6237'){return String(q.className||'').indexOf('selected')>=0?1:0;}}return -1;})()}}));"
          + "})()");

        // ═══════════ TapTap ═══════════
        // /search/users/<kw> 路径式，免登录。未清 Cookie 时 1 秒内出 10 条：
        //   a[href*="/user/"] → 文本「昵称 ⏎ [简介] ⏎ ID: N ⏎ N 粉丝 ⏎ 关注」
        //
        // **踩过的坑（第八轮实测）**：我们的 SearchPage.start() 每次搜索都
        // CookieManager.removeAllCookies()，把 taptap 的会话 cookie 一起抹了，
        // 页面首屏直接进错误态：「搜索加载失败 / 请检查网络连接后重试 / 重新加载」，
        // 一个 /user/ 链接都没有 → 显示空结果。
        // 修法：BOOT 检测到这句就点「重新加载」重试（实测点完 1.2 秒内就出 20 条）。
        PAGE.put("taptap", "https://www.taptap.cn/search/users/{kw}");
        BOOT.put("taptap",
            "(function(){"
          + " var body=document.body.innerText||'';"
          + " if(document.querySelectorAll('a[href*=\"/user/\"]').length>=3) return true;"
          + " if(/搜索加载失败|加载失败|请检查网络|网络异常|出错了/.test(body)){"
          + "  window.__qtt=(window.__qtt||0)+1;"
          + "  var T=document.querySelectorAll('a,button,div,span');"
          + "  for(var i=0;i<T.length;i++){ var e=T[i];"
          + "   if(e.children.length!==0) continue;"
          + "   var t=(e.textContent||'').trim();"
          + "   if(t!=='重新加载'&&t!=='重试'&&t!=='点击重试'&&t!=='重新尝试') continue;"
          + "   var r=e.getBoundingClientRect();"
          + "   if(r.width<=0||r.height<=0) continue;"
          + "   if(window.__qtt>6) return true;"          // 点太多次就放弃，让 CALL 报诊断
          + "   try{ e.click(); }catch(x){}"
          + "   try{ var ev=new MouseEvent('click',{bubbles:true,clientX:r.x+r.width/2,clientY:r.y+r.height/2});"
          + "    e.dispatchEvent(ev); if(e.parentElement) e.parentElement.dispatchEvent(ev); }catch(x){}"
          + "   return false; }"
          + "  if(window.__qtt>6) return true;"
          + "  if(window.__qtt) return false;"
          + "  window.__qtt=1;"
          + "  try{ location.reload(); }catch(x){}"
          + "  return false; }"
          + " if(/该用户不存在|没有找到|暂无结果|无搜索结果/.test(body)) return true;"
          + " return true; })()");
        CALL.put("taptap",
            "(function(){"
          + " var out=[],seen={};"
          + " var links=document.querySelectorAll('a[href*=\"/user/\"]');"
          + " for(var i=0;i<links.length;i++){"
          + "  var a=links[i]; var href=a.getAttribute('href')||'';"
          + "  if(!/^\\/user\\/\\d+/.test(href)) continue;"
          + "  var box=a, best=null;"
          + "  for(var k=0;k<8&&box;k++){ box=box.parentElement; if(!box) break;"
          + "   var tx=box.innerText||'';"
          + "   if(tx.length>3&&tx.length<220&&tx.indexOf('粉丝')>=0){ best=box; break; } }"
          + "  var t=(best?best.innerText:(a.innerText||''))||'';"
          + "  var lines=t.split('\\n').map(function(s){return s.trim();})"
          + "   .filter(function(s){return s.length>0;});"
          + "  var name=lines[0]||'';"
          + "  var uid=href.replace(/^\\/user\\//,'');"
          + "  if(!name||seen[uid]) continue; seen[uid]=1;"
          + "  var handle='',meta='',desc='';"
          + "  for(var j=1;j<lines.length;j++){ var s2=lines[j];"
          + "   if(/^关注$|^已关注$/.test(s2)) continue;"
          + "   var mi=s2.match(/^ID[:：]\\s*(\\w+)/); if(mi){ handle=mi[1]; continue; }"
          + "   if(/粉丝/.test(s2)){ if(!meta) meta=s2.replace(/\\s+/g,''); continue; }"
          + "   if(!desc) desc=s2; }"
          + "  out.push({n:name,h:handle,m:meta,d:desc,"
          + "   u:'https://www.taptap.cn'+href,a:''});"
          + "  if(out.length>=20) break; }"
          + " window.QuanSo.deliver(JSON.stringify({users:out,"
          + " diag:{links:links.length,failed:/搜索加载失败|请检查网络/.test(document.body.innerText||'')?1:0}}));"
          + "})()");

        // ═══════════ 优酷 ═══════════
        // /search/q_<kw>（不是 search_video，那个会撞滑块风控）。
        // 默认「影视」tab，必须点「用户」。
        //
        // **实测（第八轮）**：点击前 class="tab-li_K6Ygg "，点击后
        // class="tab-li_K6Ygg selected-key_1GXhq" —— 锚点是 selected-key。
        // 旧 BOOT 点完立刻 return true，外层就去抓了，抓到的还是影视列表，
        // 所以「搜完不会自动点用户页」。现在必须校验 selected-key 才算就绪。
        PAGE.put("youku", "https://so.youku.com/search/q_{kw}");
        BOOT.put("youku",
            "(function(){"
          + " window.__qyk=(window.__qyk||0)+1;"
          + " function userTab(){"
          + "  var T=document.querySelectorAll('div,span,a,li');"
          + "  for(var i=0;i<T.length;i++){ var e=T[i];"
          + "   if(e.children.length!==0) continue;"
          + "   if((e.textContent||'').trim()!=='用户') continue;"
          + "   var r=e.getBoundingClientRect();"
          + "   if(r.width>0&&r.height>0) return e; }"
          + "  return null; }"
          + " var e=userTab();"
          // 找不到 tab 多半是页面还没渲染完（不是没结果）：给足 25 拍（~22 秒）再放弃。
          // 旧版 10 拍（9 秒）就返回 true，然后 CALL 报 userTabSelected=-1 —— 假阴性。
          + " if(!e) return window.__qyk>25;"
          + " var cls=String(e.className||'');"
          + " var sel=cls.indexOf('selected')>=0;"
          + " var cards=document.querySelectorAll('div[class*=\"channel-card_\"]').length;"
          + " if(sel && cards>0) return true;"
          // 找到 tab 但还没选中：每拍都点一下（幂等），最多等 30 拍
          + " if(window.__qyk>30) return true;"
          + " if(!sel){"
          + "  try{ e.click(); }catch(x){}"
          + "  try{ var r=e.getBoundingClientRect();"
          + "   var ev=new MouseEvent('click',{bubbles:true,clientX:r.x+r.width/2,clientY:r.y+r.height/2});"
          + "   e.dispatchEvent(ev); if(e.parentElement) e.parentElement.dispatchEvent(ev); }catch(x){}"
          + "  return false; }"
          // 已选中但卡片还没出来：继续等
          + " return false; })()");
        CALL.put("youku",
            "(function(){"
          + " var out=[],seen={};"
          + " var cards=document.querySelectorAll('div[class*=\"channel-card_\"]');"
          + " for(var i=0;i<cards.length;i++){"
          + "  var e=cards[i]; var t=(e.innerText||'');"
          + "  if(t.indexOf('粉丝')<0) continue;"
          + "  var name='';"
          + "  var tn=e.querySelector('[class*=\"title_\"]');"
          + "  if(tn) name=(tn.innerText||'').trim();"
          + "  if(!name){ var ls=t.split('\\n').map(function(x){return x.trim();})"
          + "   .filter(function(x){return x.length>0;}); name=ls[0]||''; }"
          + "  if(!name||seen[name]) continue; seen[name]=1;"
          + "  var meta='';"
          + "  var mb=e.querySelector('[class*=\"right-bottom_\"]');"
          + "  if(mb) meta=(mb.innerText||'').split('\\n')[0].trim();"
          + "  if(!meta){ var mm=t.match(/[0-9.万]+赞\\s*·\\s*[0-9.万]+粉丝/); if(mm) meta=mm[0]; }"
          + "  var a=e.querySelector('a[href*=\"uid=\"]')||e.querySelector('a[href]');"
          + "  var url=a?a.href:'';"
          + "  out.push({n:name,h:'',m:meta,d:'',u:url,a:''});"
          + "  if(out.length>=20) break; }"
          + " var selTxt=(function(){"
          + "  var T=document.querySelectorAll('div,span,a,li');"
          + "  for(var k=0;k<T.length;k++){var q=T[k];"
          + "   if(q.children.length===0&&(q.textContent||'').trim()==='用户')"
          + "    return String(q.className||'').indexOf('selected')>=0?1:0;}"
          + "  return -1;})();"
          + " window.QuanSo.deliver(JSON.stringify({users:out,"
          + " diag:{cards:cards.length,userTabSelected:selTxt}}));"
          + "})()");

    }

    private static final Map<String, String> DONE = new HashMap<String, String>();
    /**
     * 每个平台各自的错误。
     *
     * <p>旧写法是一个全局 {@code String ERROR} —— 所有平台共用一个槽。
     * 队列里 A 平台报错、B 平台紧接着收结果时，B 会读到 A 的错误文本，
     * 于是界面出现「斗鱼主页: no call for p_zhihu」这种平台名和错误对不上的行。
     * 改成按 id 存，取的时候必须对号。
     */
    private static final Map<String, String> ERRS = new HashMap<String, String>();
    private static String PENDING;

    private WebExtract() {}

    public static boolean has(String id) { return PAGE.containsKey(id); }

    public static String page(String id, String kw) {
        String t = PAGE.get(id);
        if (t == null) return null;
        String enc;
        try { enc = java.net.URLEncoder.encode(kw, "UTF-8"); }
        catch (Throwable t2) { enc = kw; }
        return t.replace("{kw}", enc);
    }

    public static String boot(String id) { return BOOT.get(id); }

    /** 把 __KW__ 换成 JSON 字符串字面量。 */
    public static String call(String id, String kw) {
        String s = CALL.get(id);
        if (s == null) return null;
        return s.replace("__KW__", quote(kw));
    }

    private static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') sb.append('\\').append(c);
            else if (c == '\n') sb.append("\\n");
            else sb.append(c);
        }
        return sb.append('"').toString();
    }

    public static void put(String id, String json) { DONE.put(id, json); }

    public static void putError(String id, String err) {
        ERRS.put(id, err == null ? "unknown" : err);
        DONE.put(id, "{\"_error\":" + quote(err) + "}");
    }

    public static String take(String id) { return DONE.remove(id); }

    /** 取走某个平台的错误。必须传 id —— 不传就没法保证拿到的是它自己的。 */
    public static String takeError(String id) { return ERRS.remove(id); }

    public static void putPending(String id) { PENDING = id; }

    public static String peekPending() { return PENDING; }

    public static String takePending() { String p = PENDING; PENDING = null; return p; }

    /** 把原始 JSON 转成 Hit 列表。所有平台统一产出 {users:[{n,h,m,d,u,a}]}。 */
    public static List<Hit> parse(String id, String json) {
        List<Hit> out = new ArrayList<Hit>();
        if (json == null) return out;
        try {
            String s = unwrap(json);
            if (s.length() == 0) return out;
            if (s.charAt(0) == '{') parseUsers(s, out);
        } catch (Throwable ignored) {}
        return out;
    }

    /** 诊断串（anchors / bodyLen / cards），解析为空时贴给用户看，便于自查。 */
    public static String diagnostic(String json) {
        if (json == null) return "";
        try {
            String s = unwrap(json);
            org.json.JSONObject root = new org.json.JSONObject(s);
            org.json.JSONObject d = root.optJSONObject("diag");
            if (d == null) return "";
            StringBuilder sb = new StringBuilder();
            java.util.Iterator<String> it = d.keys();
            while (it.hasNext()) {
                String k = it.next();
                if (sb.length() > 0) sb.append(' ');
                sb.append(k).append('=').append(d.optString(k));
            }
            return sb.toString();
        } catch (Throwable t) { return ""; }
    }

    /** 通用解析：{users:[{n,h,m,d,u,a}]}，兼容快手 {data:{visionSearchUser:{users:[...]}}}。 */
    private static void parseUsers(String s, List<Hit> out) {
        try {
            org.json.JSONObject root = new org.json.JSONObject(s);
            org.json.JSONArray users = root.optJSONArray("users");
            if (users == null) {
                org.json.JSONObject data = root.optJSONObject("data");
                if (data != null) {
                    org.json.JSONObject vsu = data.optJSONObject("visionSearchUser");
                    if (vsu != null) users = vsu.optJSONArray("users");
                }
            }
            if (users == null) return;
            for (int i = 0; i < users.length() && out.size() < 30; i++) {
                org.json.JSONObject o = users.optJSONObject(i);
                if (o == null) continue;
                Hit h = new Hit();
                h.name = first(o, "n", "user_name", "nickname", "name");
                if (h.name.length() == 0) continue;
                h.handle = first(o, "h", "user_id", "kwaiId", "userId");
                h.meta = fmtMeta(o);
                h.desc = first(o, "d", "user_text", "signature", "desc");
                h.url = first(o, "u");
                h.avatar = first(o, "a", "headurl", "avatar");
                if (h.url.length() == 0 && h.handle.length() > 0) {
                    if (o.has("fansCount") || o.has("photoCount"))
                        h.url = "https://www.kuaishou.com/profile/" + h.handle;
                }
                out.add(h);
            }
        } catch (Throwable ignored) {}
    }

    private static String fmtMeta(org.json.JSONObject o) {
        String m = first(o, "m");
        if (m.length() > 0) return m;
        StringBuilder sb = new StringBuilder();
        long fans = o.optLong("fansCount", -1);
        if (fans >= 0) sb.append("粉丝 ").append(fmt(fans));
        long photo = o.optLong("photoCount", -1);
        if (photo >= 0) { if (sb.length() > 0) sb.append(" · "); sb.append("作品 ").append(photo); }
        if (o.optBoolean("verified", false)) { if (sb.length() > 0) sb.append(" · "); sb.append("已认证"); }
        return sb.toString();
    }

    private static String first(org.json.JSONObject o, String... keys) {
        for (String k : keys) {
            String v = o.optString(k, "");
            if (v.length() > 0 && !"null".equals(v)) return v;
        }
        return "";
    }

    /** evaluateJavascript 会加引号转义，先还原成原始 JSON 文本。 */
    private static String unwrap(String json) {
        String s = json.trim();
        if (s.startsWith("\"") && s.endsWith("\"") && s.length() > 2) {
            try {
                s = new org.json.JSONArray("[" + s + "]").getString(0);
            } catch (Throwable ignored) {}
        }
        return s;
    }

    // ── 快手：{users:[{user_name, user_id/kwaiId, headurl, user_text, fansCount}]}
    private static void parseKuaishou(String s, List<Hit> out) throws org.json.JSONException {
        org.json.JSONObject root = new org.json.JSONObject(s);
        org.json.JSONArray users = root.optJSONArray("users");
        if (users == null) return;
        for (int i = 0; i < users.length() && out.size() < 30; i++) {
            org.json.JSONObject u = users.optJSONObject(i);
            if (u == null) continue;
            Hit h = new Hit();
            h.name = u.optString("user_name", "");
            h.handle = u.optString("kwaiId", u.optString("user_id", ""));
            long fans = u.optLong("fansCount", 0);
            if (fans > 0) h.meta = "粉丝 " + fmt(fans);
            h.desc = u.optString("user_text", "");
            h.avatar = u.optString("headurl", "");
            if (h.handle.length() > 0)
                h.url = "https://www.kuaishou.com/profile/" + h.handle;
            if (h.name.length() > 0) out.add(h);
        }
    }

    // ── 小黑盒：{result:{users:[...]}} 或 {users:[...]}
    private static void parseHeybox(String s, List<Hit> out) throws org.json.JSONException {
        org.json.JSONObject root = new org.json.JSONObject(s);
        org.json.JSONArray arr = root.optJSONArray("users");
        if (arr == null) {
            org.json.JSONObject r = root.optJSONObject("result");
            if (r != null) arr = r.optJSONArray("users");
        }
        if (arr == null) return;
        for (int i = 0; i < arr.length() && out.size() < 30; i++) {
            org.json.JSONObject u = arr.optJSONObject(i);
            if (u == null) continue;
            Hit h = new Hit();
            h.name = u.optString("username", u.optString("nickname", u.optString("name", "")));
            int lv = u.optInt("level", 0);
            if (lv > 0) h.handle = "Lv." + lv;
            long fans = u.optLong("fans", u.optLong("fans_count", 0));
            if (fans > 0) h.meta = "粉丝 " + fmt(fans);
            h.desc = u.optString("bio", u.optString("signature", ""));
            h.avatar = u.optString("avatar", "");
            String uid = u.optString("userid", u.optString("user_id", ""));
            if (uid.length() > 0) h.url = "https://www.xiaoheihe.cn/community/user/" + uid;
            if (h.name.length() > 0) out.add(h);
        }
    }

    // ── 抖音：已由 CALL 脚本直接产出 users 数组
    private static void parseDouyin(String s, List<Hit> out) throws org.json.JSONException {
        org.json.JSONObject root = new org.json.JSONObject(s);
        org.json.JSONArray arr = root.optJSONArray("users");
        // 抖音老路径还带了 {raw:[...XHR 响应]}，users 为空时从 raw 里捞
        if (arr == null || arr.length() == 0) {
            org.json.JSONArray raw = root.optJSONArray("raw");
            if (raw != null) {
                for (int i = 0; i < raw.length() && out.size() < 30; i++) {
                    String one = raw.optString(i, "");
                    if (one.length() < 20) continue;
                    try {
                        org.json.JSONObject r1 = new org.json.JSONObject(one);
                        org.json.JSONArray d = r1.optJSONArray("data");
                        if (d == null) continue;
                        for (int k = 0; k < d.length() && out.size() < 30; k++) {
                            org.json.JSONObject it = d.optJSONObject(k);
                            if (it == null) continue;
                            org.json.JSONObject ui = it.optJSONObject("user_info");
                            if (ui == null) ui = it.optJSONObject("user");
                            if (ui == null) continue;
                            Hit h = new Hit();
                            h.name = ui.optString("nickname", "");
                            h.handle = ui.optString("unique_id", ui.optString("short_id", ""));
                            h.desc = ui.optString("signature", "");
                            long fans = ui.optLong("follower_count", 0);
                            if (fans > 0) h.meta = "粉丝 " + fmt(fans);
                            String uid = ui.optString("sec_uid", "");
                            if (uid.length() > 0) h.url = "https://www.douyin.com/user/" + uid;
                            if (h.name.length() > 0) out.add(h);
                        }
                    } catch (org.json.JSONException ignored) {}
                }
            }
            return;
        }
        for (int i = 0; i < arr.length() && out.size() < 30; i++) {
            org.json.JSONObject u = arr.optJSONObject(i);
            if (u != null) out.add(Hit.fromJson(u));
        }
    }

    public static String fmt(long n) {
        if (n >= 100_000_000L) return String.format(java.util.Locale.US, "%.1f亿", n / 1e8);
        if (n >= 10_000L) return String.format(java.util.Locale.US, "%.1f万", n / 1e4);
        return String.valueOf(n);
    }
}
