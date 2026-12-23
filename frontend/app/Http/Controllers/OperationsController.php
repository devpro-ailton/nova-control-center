<?php
namespace App\Http\Controllers;
use App\Support\NccApi;
use Illuminate\Http\Request;

final class OperationsController {
    public function index(Request $r){
        $api=NccApi::call('GET','/api/v4/operations',$r->session()->get('ncc_token'));
        if($api?->status()===403)abort(403);
        $data=$api?->successful()?$api->json():null;
        if(!is_array($data))$data=['sourceState'=>'UNAVAILABLE','snapshot'=>null,'pending'=>[]];
        return response()->view('auth.operations',['data'=>$data])->header('Cache-Control','no-store, private');
    }
    public function submit(Request $r){
        $target=$r->input('target');$action=$r->input('action');$confirmation=$r->input('confirmation');
        $words=['START'=>'INICIAR','STOP'=>'PARAR','RESTART'=>'REINICIAR'];
        if(!is_string($target)||!in_array($target,['nova-webui','nova-searxng'],true)||
           !is_string($action)||!isset($words[$action])||
           !is_string($confirmation)||$confirmation!==$words[$action].' '.$target)
            return redirect()->route('operations')->with('error','Confirmação ou ação inválida.');
        $api=NccApi::call('POST','/api/v4/operations',$r->session()->get('ncc_token'),
            ['target'=>$target,'action'=>$action,'confirmation'=>$confirmation]);
        if($api?->status()===202)return redirect()->route('operations')->with('status','Solicitação registrada. Atualize a página para conferir o resultado; ainda não significa que o comando foi executado.');
        return redirect()->route('operations')->with('error',NccApi::message($api));
    }
}
