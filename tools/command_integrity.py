"""Normalize only the reviewed product-origin guard; keep old command hashes normative."""
import re
ORIGIN_GUARD='''            checkRule(one("SELECT p.id FROM products p WHERE p.id=? AND (EXISTS(SELECT 1 FROM audit a WHERE a.object_id=p.id AND a.store=? AND a.event='PRODUCT_CREATED') OR EXISTS(SELECT 1 FROM supplies s JOIN lots l ON l.id=s.lot WHERE s.product=p.id AND l.store=?))",product,actor.store,actor.store)!=null,"PRODUCT_UNKNOWN_OR_FORBIDDEN")
'''
def normalize_command(source):
    return source.replace(ORIGIN_GUARD,'')
def normalize_repository(source):
    wrapper='''    @Synchronized fun saveDraft(op: String,lines: List<CartLine>,customerId: String?=null) {
        inSessionTransaction {saveDraftAuthorized(op,lines,customerId)}
    }
    private fun saveDraftAuthorized(op: String,lines: List<CartLine>,customerId: String?) {'''
    return source.replace(wrapper,'''    @Synchronized fun saveDraft(op: String,lines: List<CartLine>,customerId: String?=null) {''')
def commands(source):
    source=normalize_repository(source)
    result={}
    for match in re.finditer(r'    @Synchronized fun (\w+)\(',source):
        end=re.search(r'\n    (?:@Synchronized |private |fun |override )',source[match.end():])
        if end:
            result[match.group(1)]=source[match.start():match.end()+end.start()]
    return result
