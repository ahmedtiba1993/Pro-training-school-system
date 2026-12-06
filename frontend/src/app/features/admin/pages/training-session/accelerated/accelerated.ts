import { Component } from '@angular/core';
import { NonAccreditedSession } from '../components/non-accredited-session/non-accredited-session';

@Component({
  selector: 'app-accelerated',
  standalone: true,
  imports: [NonAccreditedSession],
  templateUrl: './accelerated.html',
  styleUrl: './accelerated.css'
})
export class Accelerated {}
