<?php
namespace App\Http\Middleware;
use App\Support\NccApi;
use Closure;
use Illuminate\Http\Request;

final class RequireNccSession {
    public function handle(Request $request,Closure $next){
        $token=$request->session()->get('ncc_token');
        if(!is_string($token)||!preg_match('/^[A-Za-z0-9_-]{43}$/D',$token))return redirect()->route('login');
        $response=NccApi::call('GET','/api/v3/auth/me',$token);
        if($response===null||$response->status()>=500)abort(503,'Autenticação temporariamente indisponível.');
        if(!$response->successful()){
            $request->session()->invalidate();$request->session()->regenerateToken();
            return redirect()->route('login')->with('error','Sessão encerrada. Entre novamente.');
        }
        $user=$response->json();
        if(!is_array($user)||!is_string($user['username']??null)||!in_array($user['role']??null,['ADMIN','OPERATOR','VIEWER'],true))abort(503);
        $request->attributes->set('ncc_user',$user);
        view()->share('nccUser',$user);
        if(($user['mustChange']??true)&&!$request->routeIs('password.form','password.update'))return redirect()->route('password.form');
        return $next($request);
    }
}
