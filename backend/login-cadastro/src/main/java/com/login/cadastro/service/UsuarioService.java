package com.login.cadastro.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.login.cadastro.dto.AlterarEmailRequest;
import com.login.cadastro.dto.AlterarSenhaRecuperacaoRequest;
import com.login.cadastro.dto.AlterarSenhaRequest;
import com.login.cadastro.dto.AlterarTelefoneRequest;
import com.login.cadastro.dto.LoginRequest;
import com.login.cadastro.dto.LoginResponse;
import com.login.cadastro.dto.UsuarioRequest;
import com.login.cadastro.dto.UsuarioResponse;
import com.login.cadastro.entity.RecuperacaoSenha;
import com.login.cadastro.entity.StatusRecuperacaoSenha;
import com.login.cadastro.entity.StatusUsuario;
import com.login.cadastro.entity.Usuario;
import com.login.cadastro.exception.CredenciaisInvalidasException;
import com.login.cadastro.exception.EmailJaCadastradoException;
import com.login.cadastro.exception.SenhaInvalidaException;
import com.login.cadastro.exception.TelefoneJaCadastradoException;
import com.login.cadastro.exception.TokenInvalidoException;
import com.login.cadastro.exception.UsuarioNaoEncontradoException;
import com.login.cadastro.repository.RecuperacaoSenhaRepository;
import com.login.cadastro.repository.UsuarioRepository;
import com.login.cadastro.security.JwtService;

@Service
public class UsuarioService {

	private final UsuarioRepository usuarioRepository;
	private final PasswordEncoder passwordEncoder;
	private final RecuperacaoSenhaRepository recuperacaoSenhaRepository;
	private final JwtService jwtService;

	public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
			RecuperacaoSenhaRepository recuperacaoSenhaRepository, JwtService jwtService) {
		this.usuarioRepository = usuarioRepository;
		this.passwordEncoder = passwordEncoder;
		this.recuperacaoSenhaRepository = recuperacaoSenhaRepository;
		this.jwtService = jwtService;

	}

	public UsuarioResponse cadastrar(UsuarioRequest usuario) {

		Usuario novoUsuario = new Usuario();

		novoUsuario.setNome(usuario.getNome());
		novoUsuario.setEmail(usuario.getEmail());
		novoUsuario.setTelefone(usuario.getTelefone());
		novoUsuario.setSenha(passwordEncoder.encode(usuario.getSenha()));
		novoUsuario.setData_nascimento(usuario.getData_nascimento());

		if (usuarioRepository.existsByEmail(usuario.getEmail())) {
			throw new EmailJaCadastradoException("E-mail ja cadastrado");
		}

		if (usuarioRepository.existsByTelefone(usuario.getTelefone())) {
			throw new TelefoneJaCadastradoException("Telefone ja cadastrado");
		}

		Usuario usuarioSalvo = usuarioRepository.save(novoUsuario);
		return new UsuarioResponse(usuarioSalvo);
	}

	public LoginResponse login(LoginRequest usuario) {

		Usuario usuarioEncontrado = usuarioRepository.findByEmail(usuario.getEmail());

		if (usuarioEncontrado == null) {

			throw new CredenciaisInvalidasException("Email ou senha invalidos");
		}

		if (!passwordEncoder.matches(usuario.getSenha(), usuarioEncontrado.getSenha())) {
			throw new CredenciaisInvalidasException("Email ou senha invalidos");
		}

		if (usuarioEncontrado.getStatus() == StatusUsuario.ATIVA) {
			String token = jwtService.generateToken(usuarioEncontrado.getEmail());
			return new LoginResponse(usuarioEncontrado, token);
		}
		throw new CredenciaisInvalidasException("Email ou senha invalidos");

	}

	public void solicitarRecuperacao(String email) {

		Usuario usuario = usuarioRepository.findByEmail(email);

		if (usuario == null) {
			return;
		}

		RecuperacaoSenha recuperacaoPendente = recuperacaoSenhaRepository
				.findFirstByUsuarioAndStatusOrderByExpiracaoDesc(usuario, StatusRecuperacaoSenha.PENDENTE);

		if (recuperacaoPendente == null || recuperacaoPendente.getExpiracao().isBefore(LocalDateTime.now())) {

			RecuperacaoSenha recuperacao = new RecuperacaoSenha();
			recuperacao.setUsuario(usuario);

			SecureRandom random = new SecureRandom();
			int token = 100000 + random.nextInt(900000);
			String tokenString = String.valueOf(token);
			recuperacao.setToken(tokenString);

			LocalDateTime expiracao = LocalDateTime.now().plusMinutes(15);
			recuperacao.setExpiracao(expiracao);

			recuperacao.setStatus(StatusRecuperacaoSenha.PENDENTE);

			recuperacaoSenhaRepository.save(recuperacao);

		}

	}

	public UsuarioResponse consultarMeuUsuario(String email) {

		Usuario usuario = usuarioRepository.findByEmail(email);

		if (usuario == null) {
			throw new UsuarioNaoEncontradoException("Usuario nao encontrado");
		}

		return new UsuarioResponse(usuario);

	}

	public void validarToken(String token) {

		RecuperacaoSenha tokenRecebido = recuperacaoSenhaRepository.findByToken(token);

		if (tokenRecebido == null) {
			throw new TokenInvalidoException("Token de recuperação inexistente ou invalido");
		}

		if (tokenRecebido.getStatus() == StatusRecuperacaoSenha.USADO) {
			throw new TokenInvalidoException("Token de recuperação inexistente ou invalido");
		}

		if (tokenRecebido.getExpiracao().isBefore(LocalDateTime.now())) {

			tokenRecebido.setStatus(StatusRecuperacaoSenha.EXPIRADO);
			recuperacaoSenhaRepository.save(tokenRecebido);
			throw new TokenInvalidoException("Token de recuperação inexistente ou invalido");
		}

	}

	public void alterarSenhaRecuperacao(AlterarSenhaRecuperacaoRequest dados) {

		RecuperacaoSenha tokenRecebido = recuperacaoSenhaRepository.findByToken(dados.getToken());

		if (tokenRecebido == null) {
			throw new TokenInvalidoException("Token de recuperação inexistente ou invalido");
		}

		if (tokenRecebido.getStatus() == StatusRecuperacaoSenha.USADO) {
			throw new TokenInvalidoException("Token de recuperação inexistente ou invalido");
		}

		if (tokenRecebido.getExpiracao().isBefore(LocalDateTime.now())) {

			tokenRecebido.setStatus(StatusRecuperacaoSenha.EXPIRADO);
			recuperacaoSenhaRepository.save(tokenRecebido);
			throw new TokenInvalidoException("Token de recuperação inexistente ou invalido");
		}

		Usuario usuario = tokenRecebido.getUsuario();
		usuario.setSenha(passwordEncoder.encode(dados.getNovaSenha()));

		usuarioRepository.save(usuario);

		tokenRecebido.setStatus(StatusRecuperacaoSenha.USADO);
		recuperacaoSenhaRepository.save(tokenRecebido);

	}

	public void alterarEmail(Integer id, AlterarEmailRequest email) {

		Usuario usuario = usuarioRepository.findById(id)
				.orElseThrow(() -> new UsuarioNaoEncontradoException("Usuario nao encontrado"));

		if (usuarioRepository.existsByEmail(email.getNovoEmail())) {
			throw new EmailJaCadastradoException("Email ja cadastrado");
		}

		usuario.setEmail(email.getNovoEmail());
		usuarioRepository.save(usuario);

	}

	public void alterarTelefone(Integer id, AlterarTelefoneRequest telefone) {

		Usuario usuario = usuarioRepository.findById(id)
				.orElseThrow(() -> new UsuarioNaoEncontradoException("Usuario nao encontrado"));

		if (usuarioRepository.existsByTelefone(telefone.getNovoTelefone())) {
			throw new TelefoneJaCadastradoException("Telefone ja cadastrado");

		}

		usuario.setTelefone(telefone.getNovoTelefone());
		usuarioRepository.save(usuario);
	}

	public void alterarSenha(Integer id, AlterarSenhaRequest senha) {

		Usuario usuario = usuarioRepository.findById(id)
				.orElseThrow(() -> new UsuarioNaoEncontradoException("Usuario nao encontrado"));

		if (!passwordEncoder.matches(senha.getSenhaAtual(), usuario.getSenha())) {
			throw new SenhaInvalidaException("Senha invalida");
		}

		if (passwordEncoder.matches(senha.getSenhaNova(), usuario.getSenha())) {
			throw new SenhaInvalidaException("Senha invalida");
		}

		usuario.setSenha(passwordEncoder.encode(senha.getSenhaNova()));
		usuarioRepository.save(usuario);
	}

}
