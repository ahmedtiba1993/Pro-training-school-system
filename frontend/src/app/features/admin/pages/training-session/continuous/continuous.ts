import { Component } from '@angular/core';
import { NonAccreditedSession } from '../components/non-accredited-session/non-accredited-session';

@Component({
  selector: 'app-continuous',
  standalone: true,
  imports: [NonAccreditedSession],
  templateUrl: './continuous.html',
  styleUrl: './continuous.css'
})
export class Continuous {}
