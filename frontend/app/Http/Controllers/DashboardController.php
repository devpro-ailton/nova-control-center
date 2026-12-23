<?php
namespace App\Http\Controllers;

use Illuminate\Http\Client\ConnectionException;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Http;

final class DashboardController
{
    public function index(Request $request)
    {
        $data = null;
        try {
            $response = Http::connectTimeout(2)->timeout(5)->acceptJson()->withToken($request->session()->get('ncc_token'))
                ->get(rtrim(config('ncc.api_url'), '/').'/api/v1/overview');
            if (in_array($response->status(), [200, 503], true)) {
                $candidate = $response->json();
                if (is_array($candidate) && is_string($candidate['sourceState'] ?? null)) {
                    $data = $candidate;
                }
            }
        } catch (ConnectionException $e) {
            // Uma falha da API não deve gerar números fictícios.
        }
        $data ??= [
            'sourceState' => 'UNAVAILABLE', 'health' => 'UNKNOWN',
            'message' => 'API Java indisponível. Verifique o serviço de monitoramento.',
            'ageSeconds' => null, 'metrics' => null, 'summary' => [], 'signals' => [],
        ];
        return response()->view('dashboard', ['data' => $data])
            ->header('Cache-Control', 'no-store')
            ->header('X-Content-Type-Options', 'nosniff')
            ->header('X-Frame-Options', 'DENY')
            ->header('Referrer-Policy', 'no-referrer')
            ->header('Content-Security-Policy', "default-src 'self'; style-src 'self' 'unsafe-inline'; script-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'");
    }
}
