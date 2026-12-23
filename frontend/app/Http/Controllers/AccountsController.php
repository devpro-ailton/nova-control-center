<?php
namespace App\Http\Controllers;
use App\Support\NccApi;
use Illuminate\Http\Request;

final class AccountsController {
    public function index(Request $r){
        $api=NccApi::call('GET','/api/v3/accounts',$r->session()->get('ncc_token'));
        if($api===null||!$api->successful())abort($api?->status()===403?403:503);
        return view('auth.accounts',['users'=>$api->json()]);
    }
    public function create(Request $r){
        $name=$r->input('username');$display=$r->input('display_name');$role=$r->input('role');$pass=$r->input('password');
        if(!is_string($name)||!is_string($display)||!is_string($role)||!is_string($pass)||
            strlen($name)>64||strlen($display)>160||strlen($pass)>72||strlen($pass)<12||$pass!==$r->input('password_confirmation'))
            return back()->with('error','Verifique os campos e a confirmação da senha.');
        $api=NccApi::call('POST','/api/v3/accounts',$r->session()->get('ncc_token'),['username'=>$name,'displayName'=>$display,'role'=>$role,'password'=>$pass]);
        return back()->with($api?->successful()?'status':'error',$api?->successful()?'Conta criada. O usuário deverá trocar a senha no primeiro acesso.':NccApi::message($api));
    }
    public function update(Request $r,string $name){
        $role=$r->input('role');$active=$r->input('active');
        if(!is_string($role)||!in_array($active,['0','1'],true))return back()->with('error','Dados inválidos.');
        $api=NccApi::call('PUT','/api/v3/accounts/'.rawurlencode($name),$r->session()->get('ncc_token'),['role'=>$role,'active'=>$active==='1']);
        return back()->with($api?->successful()?'status':'error',$api?->successful()?'Conta atualizada. As sessões anteriores foram revogadas.':NccApi::message($api));
    }
    public function reset(Request $r,string $name){
        $pass=$r->input('password');
        if(!is_string($pass)||strlen($pass)<12||strlen($pass)>72||$pass!==$r->input('password_confirmation'))return back()->with('error','Confirme uma senha temporária válida.');
        $api=NccApi::call('POST','/api/v3/accounts/'.rawurlencode($name).'/reset',$r->session()->get('ncc_token'),['password'=>$pass]);
        return back()->with($api?->successful()?'status':'error',$api?->successful()?'Senha temporária definida e sessões revogadas.':NccApi::message($api));
    }
    public function audit(Request $r){
        $api=NccApi::call('GET','/api/v3/audit',$r->session()->get('ncc_token'));
        if($api===null||!$api->successful())abort($api?->status()===403?403:503);
        return view('auth.audit',['events'=>$api->json()]);
    }
}
