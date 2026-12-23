<?php
namespace App\Http\Controllers;
use App\Support\NccApi;
use Illuminate\Http\Request;

final class AuthController {
    public function form(Request $r){
        if($r->session()->has('ncc_token'))return redirect()->route('dashboard');
        return view('auth.login');
    }
    public function login(Request $r){
        $username=$r->input('username');$password=$r->input('password');
        if(!is_string($username)||!is_string($password)||strlen($username)>64||strlen($password)>72||$password===''){
            return redirect()->route('login')->with('error','Usuário ou senha inválidos.');
        }
        $api=NccApi::call('POST','/api/v3/auth/login',null,['username'=>$username,'password'=>$password]);
        if($api===null||!$api->successful())return redirect()->route('login')->with('error',NccApi::message($api));
        $token=$api->json('token');
        if(!is_string($token)||!preg_match('/^[A-Za-z0-9_-]{43}$/D',$token))abort(503);
        $r->session()->regenerate(true);$r->session()->put('ncc_token',$token);
        return redirect()->route('dashboard');
    }
    public function logout(Request $r){
        $token=$r->session()->get('ncc_token');
        $api=is_string($token)?NccApi::call('POST','/api/v3/auth/logout',$token):null;
        $r->session()->invalidate();$r->session()->regenerateToken();
        return redirect()->route('login')->with('status',is_string($token)&&($api===null||!$api->successful())?'Sessão local encerrada. Revogação remota não confirmada.':'Sessão encerrada.');
    }
    public function passwordForm(){return view('auth.password');}
    public function password(Request $r){
        $current=$r->input('current_password');$pass=$r->input('password');$confirm=$r->input('password_confirmation');
        if(!is_string($current)||!is_string($pass)||$pass!==$confirm||strlen($pass)<12||strlen($pass)>72||strlen($current)>72)
            return back()->with('error','Verifique a senha atual e a confirmação. A nova senha deve ter 12 caracteres e até 72 bytes.');
        $api=NccApi::call('POST','/api/v3/auth/password',$r->session()->get('ncc_token'),['currentPassword'=>$current,'password'=>$pass]);
        if($api===null||!$api->successful())return back()->with('error',NccApi::message($api));
        $r->session()->invalidate();$r->session()->regenerateToken();
        return redirect()->route('login')->with('status','Senha alterada. Entre novamente.');
    }
}
