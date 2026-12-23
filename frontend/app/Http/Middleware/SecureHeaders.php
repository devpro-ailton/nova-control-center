<?php
namespace App\Http\Middleware;
use Closure;
use Illuminate\Http\Request;

final class SecureHeaders {
    public function handle(Request $request,Closure $next){
        $r=$next($request);
        $r->headers->set('Cache-Control','no-store');
        $r->headers->set('X-Content-Type-Options','nosniff');
        $r->headers->set('X-Frame-Options','DENY');
        $r->headers->set('Referrer-Policy','no-referrer');
        $r->headers->set('Content-Security-Policy',"default-src 'self'; style-src 'self' 'unsafe-inline'; script-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'");
        return $r;
    }
}
