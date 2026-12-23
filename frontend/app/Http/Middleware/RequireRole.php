<?php
namespace App\Http\Middleware;
use Closure;
use Illuminate\Http\Request;
final class RequireRole {
    public function handle(Request $request,Closure $next,string ...$roles){
        $user=$request->attributes->get('ncc_user',[]);
        if(!in_array($user['role']??null,$roles,true)||($user['mustChange']??true))abort(403);
        return $next($request);
    }
}
