import { Component, ChangeDetectorRef } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Auth } from '../services/auth';


@Component({
  imports: [FormsModule, RouterLink],
  selector: 'app-login',
  styleUrl: './login.css',
  templateUrl: './login.html',
})
export class Login {

  constructor(private router: Router,
    private auth: Auth,
    private cdr: ChangeDetectorRef) { }

  mensagem = 'Entre com seus dados para continuar';

  erroLogin = false;

  email = '';
  senha = '';

  entrar() {
    this.erroLogin = false;

    if (!this.email || !this.senha) {
      alert('Preencha o e-mail e a senha.');
      return;
    }

    this.auth.login(this.email, this.senha).subscribe({
      next: (resposta) => {
        console.log(resposta);
        localStorage.setItem('token', resposta.token);
        this.router.navigate(['home']);
      },
      error: (erro) => {
        this.erroLogin = true;
        this.mensagem = erro.error;
        this.cdr.detectChanges();
      }
    });
  }
}
