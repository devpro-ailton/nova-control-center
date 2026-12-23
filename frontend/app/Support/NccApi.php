<?php
namespace App\Support;
use Illuminate\Http\Client\ConnectionException;
use Illuminate\Http\Client\Response;
use Illuminate\Support\Facades\Http;

final class NccApi {
    public static function call(string $method,string $path,?string $token=null,?array $data=null): ?Response {
        try {
            $client=Http::connectTimeout(2)->timeout(12)->acceptJson();
            if($token!==null)$client=$client->withToken($token);
            return $client->send($method,rtrim(config('ncc.api_url'),'/').$path,$data===null?[]:['json'=>$data]);
        }catch(ConnectionException $e){return null;}
    }
    public static function message(?Response $response,string $fallback='Não foi possível concluir a solicitação.'): string {
        if($response===null)return 'API Java indisponível. Tente novamente.';
        $message=$response->json('message');
        if(is_string($message)&&strlen($message)<300)return $message;
        return match($response->status()){
            401=>'Usuário, senha ou sessão inválidos.',
            403=>'Acesso não autorizado.',
            409=>'A operação conflita com a configuração atual.',
            429=>'Muitas tentativas. Aguarde cinco minutos.',
            503=>'Banco ou serviço indisponível.',
            default=>$fallback
        };
    }
}
