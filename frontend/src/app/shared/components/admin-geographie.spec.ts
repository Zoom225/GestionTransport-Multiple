import { TestBed } from '@angular/core/testing';
import { afterEach, expect, it } from 'vitest';
import { of } from 'rxjs';
import { AdminTrajetsPage } from '../../features/admin/pages/admin-trajets-page.component';
import { TrajetsApiService } from '../../core/api/trajets-api.service';
import { ReservationsApiService } from '../../core/api/reservations-api.service';
import { AgencesApiService } from '../../core/api/agences-api.service';
import { AdminSessionService } from '../../core/auth/admin-session.service';

afterEach(() => TestBed.resetTestingModule());

function page(global: boolean): AdminTrajetsPage {
  TestBed.configureTestingModule({providers:[
    {provide:TrajetsApiService,useValue:{getAll:()=>of([
      {id:1,agenceId:1,geographie:{typeDeplacement:'DISTRICT_ABIDJAN'}},
      {id:2,agenceId:2,geographie:{typeDeplacement:'INTERURBAIN'}},
      {id:3,agenceId:1,geographie:null},
    ])}},
    {provide:AgencesApiService,useValue:{getAll:()=>of([{id:1},{id:2}])}},
    {provide:ReservationsApiService,useValue:{}},
    {provide:AdminSessionService,useValue:{isGlobalAdmin:()=>global,agenceId:()=>1}},
  ]});
  return TestBed.runInInjectionContext(()=>new AdminTrajetsPage());
}

it('conserve le périmètre AGENCE pendant le filtrage géographique', () => {
  const component=page(false);
  expect(component.filteredTrajets().map(t=>t.id)).toEqual([1,3]);
  component.filtreMode.set('INTERURBAIN');
  expect(component.filteredTrajets()).toEqual([]);
  component.filtreMode.set('DISTRICT_ABIDJAN');
  expect(component.filteredTrajets().map(t=>t.id)).toEqual([1]);
});

it('permet au GLOBAL de filtrer puis de retrouver les anciens trajets sans mode', () => {
  const component=page(true);
  component.filtreMode.set('INTERURBAIN');
  expect(component.filteredTrajets().map(t=>t.id)).toEqual([2]);
  component.filtreMode.set('');
  expect(component.filteredTrajets().map(t=>t.id)).toEqual([1,2,3]);
});
