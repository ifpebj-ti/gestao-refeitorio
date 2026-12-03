// Login local com e-mail e senha a cada iteração (#567). Mede o custo do BCrypt e da auditoria do login.
import { sleep } from 'k6';
import { login } from './lib/auth.js';
import { opcoes } from './lib/config.js';
import { resumo } from './lib/resumo.js';

const LOGIN = 'POST /api/auth/local';

export const options = opcoes([LOGIN]);

export default function () {
  login();
  // Pausa de uma pessoa entre ações: sem ela, o teste mede só a vazão máxima, e não o uso real.
  sleep(1);
}

export const handleSummary = resumo('login');
