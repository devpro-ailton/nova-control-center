<?php
namespace App\Http\Controllers;
use App\Support\NccApi;
use Illuminate\Http\Request;

final class NovaClientsController {
    public function index(Request $r){
        $api=NccApi::call('GET','/api/v3/nova/overview',$r->session()->get('ncc_token'));
        if($api?->status()===403)abort(403);
        if($api?->status()===401)abort(401);
        $data=$api?->json();
        if(!is_array($data)||!isset($data['sourceState']))$data=['sourceState'=>'UNAVAILABLE','snapshot'=>null];
        $snapshot=$data['snapshot']??null;
        $users=$snapshot['users']??[];
        $query=$r->query('q','');
        if(!is_string($query))$query='';
        $query=mb_substr(trim($query),0,100);
        if($query!=='')$users=array_values(array_filter($users,fn($u)=>mb_stripos(
            implode(' ',[$u['displayName']??'',$u['reference']??'',$u['status']??'',$u['planCode']??'',$u['subscriptionStatus']??'']),$query)!==false));
        return response()->view('auth.nova-clients',['data'=>$data,'snapshot'=>$snapshot,'users'=>$users,'query'=>$query])
            ->header('Cache-Control','no-store, private');
    }
}
