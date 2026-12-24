import { Routes } from '@angular/router';
import { Login } from './pages/login/login';
import { Imports } from './pages/imports/imports';
import { Explore } from './pages/explore/explore';

export const routes: Routes = [
  { path: 'login', component: Login, title: 'Login' },
  { path: 'imports', component: Imports, title: 'Import - Campaign Spend' },
  { path: 'explore', component: Explore, title: 'Explore - Campaign Spend' },
  { path: '**', redirectTo: '/explore' }
];
