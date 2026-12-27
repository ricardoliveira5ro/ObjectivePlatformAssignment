import { Routes } from '@angular/router';
import { Login } from './pages/login/login';
import { Imports } from './pages/imports/imports';
import { Explore } from './pages/explore/explore';
import { requiresAuth, requiresNoAuth } from './services/auth/auth-guard';

export const routes: Routes = [
  { 
    path: 'login',
    canActivate: [requiresNoAuth()],
    component: Login, 
    title: 'Login'
  },
  { 
    path: 'imports',
    component: Imports,
    canActivate: [requiresAuth()],
    title: 'Import - Campaign Spend'
  },
  { 
    path: 'explore',
    component: Explore,
    canActivate: [requiresAuth()],
    title: 'Explore - Campaign Spend'
  },
  { 
    path: '**',
    redirectTo: '/explore'
  }
];
