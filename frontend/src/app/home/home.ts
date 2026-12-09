import { Component, OnInit } from '@angular/core';
import { HttpClient } from '@angular/common/http';

@Component({
  imports: [],
  selector: 'app-home',
  styleUrl: './home.css',
  templateUrl: './home.html',
})



export class Home implements OnInit {
  
  mensagem = '';

  constructor(private http: HttpClient) {}

  testarAutenticacao(){
    this.http.get('http://localhost:8080/teste-autenticacao', {
      responseType: 'text'
  }).subscribe(resposta => {
    this.mensagem = resposta;
  });
}

  ngOnInit() {
    this.testarAutenticacao();
  }
}


