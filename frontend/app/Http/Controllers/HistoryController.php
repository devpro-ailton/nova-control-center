<?php
namespace App\Http\Controllers;

use Illuminate\Http\Client\ConnectionException;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Http;

final class HistoryController
{
    public function index(Request $request)
    {
        $period = $request->query('period', '24h');
        if (!is_string($period) || !in_array($period, ['1h','24h','7d','30d'], true)) {
            return redirect()->route('history', ['period'=>'24h']);
        }
        $data = null;
        try {
            $r = Http::connectTimeout(2)->timeout(12)->acceptJson()->withToken($request->session()->get('ncc_token'))
                ->get(rtrim(config('ncc.api_url'), '/').'/api/v2/history', ['period'=>$period]);
            if ($r->successful()) {
                $candidate = $r->json();
                if (is_array($candidate) && isset($candidate['host'], $candidate['sampleCount'])) {
                    $data = $candidate;
                }
            }
        } catch (ConnectionException $e) {
            // Não inventar dados quando o histórico estiver indisponível.
        }
        return response()->view('history', ['data'=>$data,'period'=>$period])
            ->header('Cache-Control','no-store')
            ->header('X-Content-Type-Options','nosniff')
            ->header('X-Frame-Options','DENY')
            ->header('Referrer-Policy','no-referrer')
            ->header('Content-Security-Policy',"default-src 'self'; style-src 'self' 'unsafe-inline'; script-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'");
    }
}
