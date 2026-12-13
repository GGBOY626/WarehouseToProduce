import json
from time import monotonic
from openai import AsyncOpenAI, APIError, APITimeoutError, RateLimitError
from .config import Settings
from .errors import AiError
from .schemas import ChatRequest, ChatResponse, Selection
from .tools import DESCRIPTIONS, execute
from .evidence import statements

SYSTEM = '''你是仓库库存只读助手，只回答物料、托盘、批次、货位、数量和待盘点问题。
只能调用提供的库存查询工具。禁止入库、出库、移库、删除、修改库存或任何业务数据。
所有数字必须来自工具结果；最终只输出 JSON：{"evidence_ids":[0,1]}。'''

async def answer_openai(request: ChatRequest, settings: Settings, executor=execute) -> ChatResponse:
    if request.scope.taskId is not None:
        raise AiError('AI_SCOPE', 'AI 只能查询仓库库存，请从仓库管理页面提问。', 422)
    names = ['search_products','get_warehouse_material_summary','get_batch_locations','get_pending_inventory']
    tools = [{'type':'function','function':{'name':n,'description':DESCRIPTIONS[n], 'parameters':{'type':'object','additionalProperties':False,'properties':{'query':{'type':'string'},'batch':{'type':'string'},'row':{'type':'string'},'kind':{'type':'string','enum':['','RACK','AISLE']},'lane':{'type':'string'},'productId':{'type':['integer','null']},'unknownOnly':{'type':'boolean'}},'required':[]}}} for n in names]
    client=AsyncOpenAI(api_key=settings.openai_api_key.get_secret_value(),base_url=settings.openai_base_url.rstrip('/'),timeout=settings.request_timeout)
    messages=[{'role':'system','content':SYSTEM},{'role':'user','content':json.dumps({'question':request.message,'page_scope':request.scope.model_dump()},ensure_ascii=False)}]
    results=[]
    try:
        for _ in range(settings.max_rounds):
            response=await client.chat.completions.create(model=settings.openai_model,messages=messages,tools=tools,tool_choice='auto',temperature=0,max_tokens=settings.max_output_tokens)
            message=response.choices[0].message
            if not message.tool_calls:
                try: chosen=Selection.model_validate_json((message.content or '').removeprefix('```json').removesuffix('```').strip()).evidence_ids
                except Exception: chosen=[]
                evidence=statements(results)
                return ChatResponse(answer='\n'.join(evidence[i] for i in chosen if 0<=i<len(evidence)) or '请明确要查询的物料、批次或货位。',results=results)
            messages.append(message.model_dump(exclude_none=True))
            for call in message.tool_calls:
                if call.function.name not in names: raise AiError('TOOL_SCOPE','只允许库存查询工具。',422)
                result=await executor(settings,request.ticket,call.function.name,json.loads(call.function.arguments or '{}'))
                results.append(result)
                messages.append({'role':'tool','tool_call_id':call.id,'content':json.dumps({**result.model_dump(mode='json'),'evidence':statements(results)},ensure_ascii=False)})
            if any(call.function.name != 'search_products' for call in message.tool_calls):
                return ChatResponse(answer='\n'.join(statements(results)),results=results)
        raise AiError('ROUND_LIMIT','查询轮次超过上限，请缩小问题范围。',422)
    except RateLimitError: raise AiError('OPENAI_QUOTA','AI 配额或频率受限，请稍后重试。',429)
    except APITimeoutError: raise AiError('OPENAI_TIMEOUT','AI 请求超时，请稍后重试。',504)
    except APIError: raise AiError('OPENAI_API','AI 服务调用失败，请检查模型和接口配置。',503)
    finally: await client.close()
