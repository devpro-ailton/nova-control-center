<?php
use Illuminate\Support\Facades\Route;
use App\Http\Controllers\{DashboardController,HistoryController,AuthController,AccountsController,NovaClientsController,OperationsController,GovernanceController};
use App\Http\Middleware\{RequireNccSession,RequireRole};

Route::get('/health',fn()=>response()->json(['status'=>'UP']));
Route::get('/login',[AuthController::class,'form'])->name('login');
Route::post('/login',[AuthController::class,'login'])->name('login.submit');
Route::post('/logout',[AuthController::class,'logout'])->name('logout');
Route::middleware(RequireNccSession::class)->group(function(){
    Route::get('/password',[AuthController::class,'passwordForm'])->name('password.form');
    Route::post('/password',[AuthController::class,'password'])->name('password.update');
    Route::get('/',[DashboardController::class,'index'])->name('dashboard');
    Route::get('/history',[HistoryController::class,'index'])->name('history');
    Route::middleware(RequireRole::class.':ADMIN')->group(function(){
        Route::get('/accounts',[AccountsController::class,'index'])->name('accounts');
        Route::get('/nova',[NovaClientsController::class,'index'])->name('nova.clients');
        Route::get('/operations',[OperationsController::class,'index'])->name('operations');
        Route::get('/governance',[GovernanceController::class,'index'])->name('governance');
        Route::post('/governance/settings',[GovernanceController::class,'settings'])->name('governance.settings');
        Route::post('/governance/incidents/{id}/ack',[GovernanceController::class,'acknowledge'])->where('id','[0-9]{1,18}')->name('governance.ack');
        Route::post('/governance/followups',[GovernanceController::class,'followup'])->name('governance.followup');
        Route::post('/operations',[OperationsController::class,'submit'])->name('operations.submit');
        Route::post('/accounts',[AccountsController::class,'create'])->name('accounts.create');
        Route::post('/accounts/{name}/update',[AccountsController::class,'update'])->where('name','[a-z0-9][a-z0-9_.-]{2,31}')->name('accounts.update');
        Route::post('/accounts/{name}/reset',[AccountsController::class,'reset'])->where('name','[a-z0-9][a-z0-9_.-]{2,31}')->name('accounts.reset');
    });
    Route::get('/audit',[AccountsController::class,'audit'])->middleware(RequireRole::class.':ADMIN,OPERATOR')->name('audit');
});
