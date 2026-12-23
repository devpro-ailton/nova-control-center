<?php
namespace App\Http\Controllers;
use App\Support\NccApi;
use Illuminate\Http\Request;

final class GovernanceController {
    public function index(Request $r){
        $api=NccApi::call('GET','/api/v5/governance',$r->session()->get('ncc_token'));
        if($api?->status()===403)abort(403);
        $data=$api?->successful()?$api->json():null;
        return response()->view('auth.governance',['data'=>is_array($data)?$data:null])->header('Cache-Control','no-store, private');
    }
    private function result($api,string $success){
        return redirect()->route('governance')->with($api?->successful()?'status':'error',$api?->successful()?$success:NccApi::message($api));
    }
    public function settings(Request $r){
        $fields=['cpu','memory','disk','gpuTemp','vram','dailyBeta','monthlyTokens'];
        $limits=[];
        foreach($fields as $f){
            $value=$r->input($f);
            if(!is_string($value)||!preg_match('/^[0-9]{1,3}$/D',$value))return redirect()->route('governance')->with('error','Informe limites numéricos válidos.');
            $limits[$f]=(int)$value;
        }
        $revision=$r->input('revision');
        if(!is_string($revision)||!preg_match('/^[0-9]{1,15}$/D',$revision))return redirect()->route('governance')->with('error','Atualize a configuração.');
        $api=NccApi::call('PUT','/api/v5/governance/settings',$r->session()->get('ncc_token'),['thresholds'=>$limits,'revision'=>(int)$revision]);
        return $this->result($api,'Limites de alerta locais atualizados.');
    }
    public function acknowledge(Request $r,string $id){
        return $this->result(NccApi::call('POST','/api/v5/governance/incidents/'.$id.'/ack',$r->session()->get('ncc_token')),'Alerta reconhecido. A condição seguirá monitorada.');
    }
    public function followup(Request $r){
        $type=$r->input('subjectType');$ref=$r->input('reference');$snapshot=$r->input('snapshotAt');$note=$r->input('note');
        if(!is_string($type)||!in_array($type,['CLIENT','PLAN'],true)||!is_string($ref)||mb_strlen($ref)>100||
           !is_string($snapshot)||strlen($snapshot)>35||!is_string($note)||mb_strlen($note)>500||trim($note)==='')
            return redirect()->route('governance')->with('error','Selecione um registro e escreva uma observação válida.');
        return $this->result(NccApi::call('POST','/api/v5/governance/followups',$r->session()->get('ncc_token'),[
            'subjectType'=>$type,'reference'=>$ref,'snapshotAt'=>$snapshot,'note'=>$note]),'Acompanhamento local registrado.');
    }
}
