@if(session('status'))<div class="banner good" role="status">{{ session('status') }}</div>@endif
@if(session('error'))<div class="banner warn" role="alert">{{ session('error') }}</div>@endif
