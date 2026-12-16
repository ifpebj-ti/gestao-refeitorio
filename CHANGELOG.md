# Changelog

## [0.29.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.28.0...gestao-refeitorio-v0.29.0) (2026-12-16)


### Features

* **devops:** publicar imagens Docker multiarch ([fbcb8d8](https://github.com/ifpebj-ti/gestao-refeitorio/commit/fbcb8d8d60ec642215d496be7246fb61042b22d6))
* **security:** higienizar dados residuais de testes ([4468d83](https://github.com/ifpebj-ti/gestao-refeitorio/commit/4468d83c16b73a640c2b71a715258f88648aac06))
* **security:** higienizar dados residuais de testes ([8f6bfd3](https://github.com/ifpebj-ti/gestao-refeitorio/commit/8f6bfd342a0d7be5f6cdd233053cac12e30cfa27))


### Bug Fixes

* **infra:** corrigir namespace do exportador de logs ([f029ab4](https://github.com/ifpebj-ti/gestao-refeitorio/commit/f029ab42c3f1bfed9e77b3551b5d0f218d1d9e30))
* **infra:** corrigir namespace do exportador de logs ([943d645](https://github.com/ifpebj-ti/gestao-refeitorio/commit/943d645dbe7ea1899351d1591947de8d176c48e0))
* **infra:** definir DNS do proxy explicitamente ([7b49957](https://github.com/ifpebj-ti/gestao-refeitorio/commit/7b499578387657d232bd0290fd8a4c4986953bcb))

## [0.28.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.27.0...gestao-refeitorio-v0.28.0) (2026-12-16)


### Features

* **infra:** preservar logs de produção no OCI ([88e86be](https://github.com/ifpebj-ti/gestao-refeitorio/commit/88e86bed5926ee18f9069af055bddfb482ccb5d1))

## [0.27.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.26.0...gestao-refeitorio-v0.27.0) (2026-12-15)


### Features

* adiciona novos templates de issues ([6c7cf40](https://github.com/ifpebj-ti/gestao-refeitorio/commit/6c7cf409e2a7a7cf16827242066b2f408264a876))
* adiciona novos templates de issues ([b4c21c6](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b4c21c6df8396704379ce28ae0a4f0d9dfc8562d))


### Bug Fixes

* **devsecops:** preservar imagens de release ([b6eec5c](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b6eec5cb19f84e6546745902e92f7ce589cb2438))
* **devsecops:** remover exceção expirada do Trivy ([3df11df](https://github.com/ifpebj-ti/gestao-refeitorio/commit/3df11df0202ade501098bbf9994703973bd9feea))
* **estoque:** busca global sem acento, dropdown de fornecedores e ste… ([0df1c51](https://github.com/ifpebj-ti/gestao-refeitorio/commit/0df1c519d1724d989695a1498c7a227d2ba61849))
* **estoque:** busca global sem acento, dropdown de fornecedores e step numerico ([2668d1d](https://github.com/ifpebj-ti/gestao-refeitorio/commit/2668d1d9d61f454f631e8d93a8405cbd651f3d81))
* **estoque:** preserva erro de foto invalida e remove validacao duplicada; cobre AppShell e CardapioTv (86.9% branches) ([#588](https://github.com/ifpebj-ti/gestao-refeitorio/issues/588)) ([33a2b70](https://github.com/ifpebj-ti/gestao-refeitorio/commit/33a2b70d4fc5b63757196a0f868024e62c8634dd))
* trivy ignore 596 ([4e278a8](https://github.com/ifpebj-ti/gestao-refeitorio/commit/4e278a8b2ca7083e829021637b0b6660887e0df9))

## [0.26.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.25.1...gestao-refeitorio-v0.26.0) (2026-12-09)


### Features

* **devsecops:** automatizar testes de carga com k6 ([#566](https://github.com/ifpebj-ti/gestao-refeitorio/issues/566)) ([bfae628](https://github.com/ifpebj-ti/gestao-refeitorio/commit/bfae628f546c4a869acb89db65d02526375645b6))
* **devsecops:** automatizar testes de carga com k6 ([#566](https://github.com/ifpebj-ti/gestao-refeitorio/issues/566)) ([99bccea](https://github.com/ifpebj-ti/gestao-refeitorio/commit/99bcceab57a74c5788af5ec0a3d428a03f4dfedc))


### Bug Fixes

* **ci:** persistir dependências Maven nas camadas ([#571](https://github.com/ifpebj-ti/gestao-refeitorio/issues/571)) ([0255f5b](https://github.com/ifpebj-ti/gestao-refeitorio/commit/0255f5b774c00b76fa84d0148cd719bc5dd356a0))
* **ci:** persistir dependências Maven nas camadas ([#571](https://github.com/ifpebj-ti/gestao-refeitorio/issues/571)) ([d0281aa](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d0281aa0933cfa1c0971ba4bf5be4db9454fe256))
* **security:** corrigir sanitização do relatório k6 ([#566](https://github.com/ifpebj-ti/gestao-refeitorio/issues/566)) ([1f7c2f2](https://github.com/ifpebj-ti/gestao-refeitorio/commit/1f7c2f28dad4d7e951964c2ac9ffffb0e11b0efd))

## [0.25.1](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.25.0...gestao-refeitorio-v0.25.1) (2026-12-08)


### Bug Fixes

* permitir migrations pendentes no deploy ([ad7afb6](https://github.com/ifpebj-ti/gestao-refeitorio/commit/ad7afb6b4b233a428ac48406c1166c1fbe5f3263))
* permitir migrations pendentes no deploy ([a89cd90](https://github.com/ifpebj-ti/gestao-refeitorio/commit/a89cd90c13365a7fa6c81493b3d6533ad5de7cff))

## [0.25.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.24.1...gestao-refeitorio-v0.25.0) (2026-12-04)


### Features

* adiciona a trilha de auditoria só de inclusão e a consulta pelo ADMIN [#470](https://github.com/ifpebj-ti/gestao-refeitorio/issues/470) ([9d97ee7](https://github.com/ifpebj-ti/gestao-refeitorio/commit/9d97ee77649fa28f62b3e1221802f252f31515c8))
* adiciona trilha de auditoria e anonimização de contas ([8d5daf9](https://github.com/ifpebj-ti/gestao-refeitorio/commit/8d5daf942cd9df6939c68164d52be8a8b2d2dd27))
* envia a confirmação ao desativar usuário e remover senha no front [#467](https://github.com/ifpebj-ti/gestao-refeitorio/issues/467) ([3e08e68](https://github.com/ifpebj-ti/gestao-refeitorio/commit/3e08e687f964e3ec80e881ce120e8f9bde594086))
* exige confirmação ao desativar e remover senha e avisa o dono da conta por e-mail [#467](https://github.com/ifpebj-ti/gestao-refeitorio/issues/467) ([804158c](https://github.com/ifpebj-ti/gestao-refeitorio/commit/804158ca934908f0e6260e3035ceb6d3c2bee330))
* exige confirmação nas operações destrutivas de usuários e avisa o dono da conta por e-mail ([d42f721](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d42f72110398132c903848041193987fff7731ed))
* mascara os e-mails registrados nos logs da aplicação [#509](https://github.com/ifpebj-ti/gestao-refeitorio/issues/509) ([dc7dd46](https://github.com/ifpebj-ti/gestao-refeitorio/commit/dc7dd46a03b8f8a8db79c59e856cfb2238c0cfc9))
* registra as ações do ADMIN e os logins na auditoria e adiciona a anonimização de contas [#470](https://github.com/ifpebj-ti/gestao-refeitorio/issues/470) ([7c0f959](https://github.com/ifpebj-ti/gestao-refeitorio/commit/7c0f9592b72fabb5784cb45a3f15f2c01c7cf922))
* **usuarios:** adiciona acao de reativar usuario na tela de usuarios ([#560](https://github.com/ifpebj-ti/gestao-refeitorio/issues/560)) ([7a7f33a](https://github.com/ifpebj-ti/gestao-refeitorio/commit/7a7f33a216e91a893ca5a659c4384dcd54c5b89e))
* **usuarios:** adiciona acao de reativar usuario na tela de usuarios ([#560](https://github.com/ifpebj-ti/gestao-refeitorio/issues/560)) ([920f06b](https://github.com/ifpebj-ti/gestao-refeitorio/commit/920f06b8b67666ba8306ddd8a595211179f9dc06))


### Bug Fixes

* aceita só o cookie token e passa o cookie de sessão para SameSite Strict [#461](https://github.com/ifpebj-ti/gestao-refeitorio/issues/461) ([21f0c4e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/21f0c4eb38ff6eba61bb25c44ec20c2fea4a9b98))
* alinha as validações de entrada aos limites das colunas e responde 400 em violação de integridade [#486](https://github.com/ifpebj-ti/gestao-refeitorio/issues/486) ([9af8b88](https://github.com/ifpebj-ti/gestao-refeitorio/commit/9af8b882684d7d65be72fba26f303e2a831b1a81))
* alinha validações de entrada aos limites do banco ([77c3073](https://github.com/ifpebj-ti/gestao-refeitorio/commit/77c307309a4fba60b376765aa09d3ff9e6049ffa))
* checa o perfil antes da leitura e da validação do corpo [#490](https://github.com/ifpebj-ti/gestao-refeitorio/issues/490) ([9136a36](https://github.com/ifpebj-ti/gestao-refeitorio/commit/9136a3613872c43fb971ee3ea8c23c8732a3642f))
* checa o perfil antes da validação do corpo ([f2e54e2](https://github.com/ifpebj-ti/gestao-refeitorio/commit/f2e54e267891275edcc5781a6bce9316bf466c8e))
* remove o cookie JWT legado e passa o cookie de sessão para SameSite Strict ([7f5056d](https://github.com/ifpebj-ti/gestao-refeitorio/commit/7f5056dcf50e2d51ef2d754f5d29ad4b3347c4da))
* remove os segredos padrão do application.yml e mascara os e-mails nos logs ([6de7664](https://github.com/ifpebj-ti/gestao-refeitorio/commit/6de7664add0797c3f9f1d85163d3c60b7e391deb))
* remove os valores padrão de JWT_SECRET e da senha do banco no application.yml [#509](https://github.com/ifpebj-ti/gestao-refeitorio/issues/509) ([958a995](https://github.com/ifpebj-ti/gestao-refeitorio/commit/958a99548416961396725af9af28c91de5903c2d))
* restaura a migration V4 original e normaliza os UUIDs dos locais na V37 ([d129eb7](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d129eb77a2d22e49044be0faaced6db9d3278981))
* restaura a migration V4 original e normaliza os UUIDs dos locais na V37 [#547](https://github.com/ifpebj-ti/gestao-refeitorio/issues/547) ([d6ae714](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d6ae7140e536d3ef3ff3ff4c3f2ac78842f66819))


### Performance Improvements

* remove as consultas por produto da listagem de produtos [#573](https://github.com/ifpebj-ti/gestao-refeitorio/issues/573) ([7676574](https://github.com/ifpebj-ti/gestao-refeitorio/commit/76765741730115835bd351b2b2345ac734b3fe3e))
* remove as consultas por produto da listagem de produtos [#573](https://github.com/ifpebj-ti/gestao-refeitorio/issues/573) ([b07df56](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b07df56009eb57529ab0c44ed322e190df2b7ed4))

## [0.24.1](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.24.0...gestao-refeitorio-v0.24.1) (2026-12-01)


### Bug Fixes

* adiciona cabeçalhos seguros aos downloads ([ccbcf36](https://github.com/ifpebj-ti/gestao-refeitorio/commit/ccbcf36d35dbe8bd0c1548cab22767f84773c431))
* adiciona cabeçalhos seguros aos downloads de relatórios, documentos e fotos [#492](https://github.com/ifpebj-ti/gestao-refeitorio/issues/492) ([00d9acd](https://github.com/ifpebj-ti/gestao-refeitorio/commit/00d9acd69eb446f14273c1cb901289e62c28dbde))
* limita o período das consultas a 366 dias e a datas entre 2020 e o ano seguinte [#478](https://github.com/ifpebj-ti/gestao-refeitorio/issues/478) ([17d9caa](https://github.com/ifpebj-ti/gestao-refeitorio/commit/17d9caa8b367a0acb710876b290cd404ed069571))
* limita períodos de relatórios e datas aceitas nas consultas ([9ce67c9](https://github.com/ifpebj-ti/gestao-refeitorio/commit/9ce67c9f9a9e8a49cd36e1c5d7146acf04dc67a3))

## [0.24.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.23.1...gestao-refeitorio-v0.24.0) (2026-12-01)


### Features

* **devsecops:** adiciona DAST efêmero obrigatório ([#511](https://github.com/ifpebj-ti/gestao-refeitorio/issues/511)) ([68163c4](https://github.com/ifpebj-ti/gestao-refeitorio/commit/68163c4a855f29c6ae20b8363505fb07ec2362a3))
* reforçar controles DevSecOps da auditoria ([c826b21](https://github.com/ifpebj-ti/gestao-refeitorio/commit/c826b210d011c2a7702282dd36827628a05b336a))
* reforçar controles DevSecOps da auditoria ([b8fc422](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b8fc4228be88507a84f75afd3d047ab03181c566))


### Bug Fixes

* alinhar teste aos gates de DAST ([2b9208b](https://github.com/ifpebj-ti/gestao-refeitorio/commit/2b9208bfbfb99bea54f0ac1e5cd8ed170a8948b7))
* **ci:** prevenção de canos quebrados em testes de cobertura de crachás ([78ca092](https://github.com/ifpebj-ti/gestao-refeitorio/commit/78ca092a9d9fdab6ef21e9cc6cbbd2446714258e))
* **ci:** prevenção de canos quebrados em testes de cobertura de crachás ([99d0de8](https://github.com/ifpebj-ti/gestao-refeitorio/commit/99d0de8ba4e63a4d2cd10eefed91692493fe39f2))
* configurar banco efêmero do DAST ([1b96657](https://github.com/ifpebj-ti/gestao-refeitorio/commit/1b96657abd10b38ec8154e3b2e05f0bf3bf78384))
* parametrizar banco na configuração de roles ([52d760b](https://github.com/ifpebj-ti/gestao-refeitorio/commit/52d760b56c56efb3141b02ac37e9fc16c188fbf1))
* reutilizar imagens aprovadas no DAST ([df30bc7](https://github.com/ifpebj-ti/gestao-refeitorio/commit/df30bc72ef28b793d609c93b80a65e515cde66cf))
* revalidar governança ao editar PR ([382d679](https://github.com/ifpebj-ti/gestao-refeitorio/commit/382d679f71857317e4192f7654dc6b5e56c71381))
* **security:** remediação de vulnerabilidade crítica de cross-spawn ([ab01e3c](https://github.com/ifpebj-ti/gestao-refeitorio/commit/ab01e3c16ac89ae27eb60e722ceda6a71578358b))
* **security:** remediação de vulnerabilidade crítica de cross-spawn ([0beb8b9](https://github.com/ifpebj-ti/gestao-refeitorio/commit/0beb8b9b08c29529266a990aef8df50668ae1a32))

## [0.23.1](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.23.0...gestao-refeitorio-v0.23.1) (2026-12-01)


### Bug Fixes

* **cd:** aplicar configuração do proxy no deploy ([1435f11](https://github.com/ifpebj-ti/gestao-refeitorio/commit/1435f1176de591e5403bacc2d4d1e7e77f175d5a))
* **cd:** aplicar configuração do proxy no deploy ([1193464](https://github.com/ifpebj-ti/gestao-refeitorio/commit/1193464cc2888b3cf7214b85e1a5e72b23f12fe7))

## [0.23.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.22.0...gestao-refeitorio-v0.23.0) (2026-11-30)


### Features

* **cardapio:** migra grade semanal para o backend e adiciona edicao/exclusao ([#504](https://github.com/ifpebj-ti/gestao-refeitorio/issues/504), [#452](https://github.com/ifpebj-ti/gestao-refeitorio/issues/452)) ([d599978](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d5999785e979b6a2863e3abf153cb8cf75907899))
* **cardapio:** migra grade semanal para o backend e adiciona edicao/exclusao ([#504](https://github.com/ifpebj-ti/gestao-refeitorio/issues/504), [#452](https://github.com/ifpebj-ti/gestao-refeitorio/issues/452)) ([229efae](https://github.com/ifpebj-ti/gestao-refeitorio/commit/229efae9def244428bb40b710ca0bb5fd0331096))
* **frontend:** integra paginacao nas listagens da aplicacao ([#453](https://github.com/ifpebj-ti/gestao-refeitorio/issues/453)) ([b38128f](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b38128f1d0d8caf8761876e448ab4bc5f7a6d574))
* **frontend:** integra paginacao nas listagens da aplicacao ([#453](https://github.com/ifpebj-ti/gestao-refeitorio/issues/453)) ([b83d99f](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b83d99fcae0bb72e8de2c3b8536b31e4f5b3f73d))
* **seguranca:** gera CSP com nonce no middleware e layout dinamico ([#506](https://github.com/ifpebj-ti/gestao-refeitorio/issues/506)) ([e00fa8e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/e00fa8e447fcbfa35d5b4844bed429ea94056a51))
* **seguranca:** gera CSP com nonce no middleware e layout dinamico [#506](https://github.com/ifpebj-ti/gestao-refeitorio/issues/506) ([de3a0c2](https://github.com/ifpebj-ti/gestao-refeitorio/commit/de3a0c2c6bfd99d62e0f577a25fca399441e18f2))
* **usuarios:** adapta provedor Google/Local, convite por e-mail e redefinicao de senha ([#424](https://github.com/ifpebj-ti/gestao-refeitorio/issues/424), [#425](https://github.com/ifpebj-ti/gestao-refeitorio/issues/425), [#426](https://github.com/ifpebj-ti/gestao-refeitorio/issues/426)) ([f8c3cac](https://github.com/ifpebj-ti/gestao-refeitorio/commit/f8c3cac61384cb7996c0991c1d059c35868801d1))
* **usuarios:** adapta provedor Google/Local, convite por e-mail e redefinicao de senha ([#424](https://github.com/ifpebj-ti/gestao-refeitorio/issues/424), [#425](https://github.com/ifpebj-ti/gestao-refeitorio/issues/425), [#426](https://github.com/ifpebj-ti/gestao-refeitorio/issues/426)) ([51041de](https://github.com/ifpebj-ti/gestao-refeitorio/commit/51041deb24390e2ec1187e87f39cac5b1c8c70ef))


### Bug Fixes

* **devsecops:** permitir CSP baseado em nonce do Next.js via Nginx ([d7c13ab](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d7c13ab40e497885da9226d6c8ae862ea0003696))
* limita grandezas do cardápio e calcula projeções com escala fixa ([177caf2](https://github.com/ifpebj-ti/gestao-refeitorio/commit/177caf2d7e2ce72990d24ca5a1cd2c44b3453322))
* limita grandezas do cardápio e calcula projeções com escala fixa [#477](https://github.com/ifpebj-ti/gestao-refeitorio/issues/477) ([6ec9344](https://github.com/ifpebj-ti/gestao-refeitorio/commit/6ec9344f2b06538d354ffeada63df6c3c6c3191e))
* **segurança:** alinhar testes de segurança do Nginx com CSP baseada em nonce ([b3d1e0e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b3d1e0e36466b09a2aafec4456a3d86bd8964b32))

## [0.22.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.21.0...gestao-refeitorio-v0.22.0) (2026-11-30)


### Features

* garante unicidade de produtos por nome sem diferenciar maiúsculas, acentos e espaços [#472](https://github.com/ifpebj-ti/gestao-refeitorio/issues/472) ([febb0b2](https://github.com/ifpebj-ti/gestao-refeitorio/commit/febb0b2008404aabc35caded899cba33bfa8c253))
* revoga sessões JWT no logout e na troca de senha, perfil ou status ([95fb3f5](https://github.com/ifpebj-ti/gestao-refeitorio/commit/95fb3f5470d6ceed8ae2eab4afc70239232762c7))
* revoga sessões JWT no logout e na troca de senha, perfil ou status e reduz a sessão da cozinha para 12 horas [#460](https://github.com/ifpebj-ti/gestao-refeitorio/issues/460) ([c563dcc](https://github.com/ifpebj-ti/gestao-refeitorio/commit/c563dcc375cfa18a01fdc9ac3eef9691f3b60973))


### Bug Fixes

* bloqueia login por e-mail e IP com limite por conta e aviso ao ADMIN ([de26302](https://github.com/ifpebj-ti/gestao-refeitorio/commit/de2630216d78d88e17d4d307ec4f5da71f5113d5))
* bloqueia login por e-mail e IP com limite por conta e aviso ao ADMIN [#507](https://github.com/ifpebj-ti/gestao-refeitorio/issues/507) ([f5104d6](https://github.com/ifpebj-ti/gestao-refeitorio/commit/f5104d6dbef0ad9fe3ddc177b263706f3d18142b))

## [0.21.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.20.0...gestao-refeitorio-v0.21.0) (2026-11-30)


### Features

* adiciona cardápio semanal no backend com escrita restrita e mural público para as TVs ([e75115a](https://github.com/ifpebj-ti/gestao-refeitorio/commit/e75115af0f99641a6e7d4540454c56d5ce6d7912))
* adiciona cardápio semanal no backend com escrita restrita e mural público para as TVs [#508](https://github.com/ifpebj-ti/gestao-refeitorio/issues/508) ([ed369b9](https://github.com/ifpebj-ti/gestao-refeitorio/commit/ed369b9c737a33b20408dcf709aa86b0b0cf30e0))
* adiciona paginação opcional às listagens de usuários, produtos, movimentações, notas e remetentes [#487](https://github.com/ifpebj-ti/gestao-refeitorio/issues/487) ([05a5a5d](https://github.com/ifpebj-ti/gestao-refeitorio/commit/05a5a5dd44be596869899bb54ef133f01c4341f2))
* adiciona paginação opcional às listagens e limite de requisições por usuário ([f1a8ba5](https://github.com/ifpebj-ti/gestao-refeitorio/commit/f1a8ba544003afcab2b4739785957d32ee76acee))
* **auth:** restaura sessao via /api/auth/me, remove window.name e adiciona POST no login ([#489](https://github.com/ifpebj-ti/gestao-refeitorio/issues/489), [#503](https://github.com/ifpebj-ti/gestao-refeitorio/issues/503)) ([0c3b817](https://github.com/ifpebj-ti/gestao-refeitorio/commit/0c3b8179a1a804c71da956a8ce9b40fe8c4fb1a0))
* **auth:** restaura sessao via /api/auth/me, remove window.name e adiciona POST no login ([#489](https://github.com/ifpebj-ti/gestao-refeitorio/issues/489), [#503](https://github.com/ifpebj-ti/gestao-refeitorio/issues/503)) ([5492fb8](https://github.com/ifpebj-ti/gestao-refeitorio/commit/5492fb867b55c3d40d40392f312112ee0934a07e))
* bloqueia auto-rebaixamento de ADMIN e adiciona reativação de usuário [#471](https://github.com/ifpebj-ti/gestao-refeitorio/issues/471) ([a2a1f29](https://github.com/ifpebj-ti/gestao-refeitorio/commit/a2a1f296752577a4e776e49274d0b7b529d2c4d2))
* emite cookie XSRF-TOKEN legível pelo front e grava cookie de sessão no login local [#488](https://github.com/ifpebj-ti/gestao-refeitorio/issues/488) ([590cbf7](https://github.com/ifpebj-ti/gestao-refeitorio/commit/590cbf7569f3d422933d7bed57c7ef284b8785c2))
* **front:** substitui UUIDs fixos de locais de armazenamento por consulta a API ([#421](https://github.com/ifpebj-ti/gestao-refeitorio/issues/421)) ([d97974b](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d97974b8ed9ca6ac86d38ed1d3a28cbaa8ace0fa))
* **front:** substitui UUIDs fixos de locais de armazenamento por consulta à API ([#421](https://github.com/ifpebj-ti/gestao-refeitorio/issues/421)) ([2e38518](https://github.com/ifpebj-ti/gestao-refeitorio/commit/2e38518d37ac960702f9c5fe76353a12ba8c0b5f))
* gera senha inicial aleatória e envia por e-mail no cadastro de conta local ([2930962](https://github.com/ifpebj-ti/gestao-refeitorio/commit/2930962f862e39735d870dd807fc044668e2abfc))
* gera senha inicial aleatória e envia por e-mail no cadastro de conta local [#462](https://github.com/ifpebj-ti/gestao-refeitorio/issues/462) ([6eebdd6](https://github.com/ifpebj-ti/gestao-refeitorio/commit/6eebdd6c56d2a439f92601632e5cfbff18e81467))
* impede cardápios e itens duplicados e adiciona edição e exclusão de cardápio ([a47fe77](https://github.com/ifpebj-ti/gestao-refeitorio/commit/a47fe774db436e03c2729ffae0a3b1ef9b3fd229))
* impede cardápios e itens duplicados e adiciona edição e exclusão de cardápio [#476](https://github.com/ifpebj-ti/gestao-refeitorio/issues/476) ([0c10757](https://github.com/ifpebj-ti/gestao-refeitorio/commit/0c107577c555af8dd61c67b0d969b52fa8cf7fbd))
* limita requisições por usuário autenticado com resposta 429 e Retry-After [#487](https://github.com/ifpebj-ti/gestao-refeitorio/issues/487) ([bef01f2](https://github.com/ifpebj-ti/gestao-refeitorio/commit/bef01f2283decac13bad1246739dfe09cba800da))
* redefine senha local por geração automática e envio por e-mail ([a3f91bd](https://github.com/ifpebj-ti/gestao-refeitorio/commit/a3f91bdcfa2e1a3787687e060517ac88eb8350cf))
* redefine senha local por geração automática e envio por e-mail [#463](https://github.com/ifpebj-ti/gestao-refeitorio/issues/463) ([5a744e5](https://github.com/ifpebj-ti/gestao-refeitorio/commit/5a744e55f88abd42445138b313852331b7ece5af))
* restaura locais de armazenamento padrão e adiciona endpoint de listagem [#473](https://github.com/ifpebj-ti/gestao-refeitorio/issues/473) ([a7a28a9](https://github.com/ifpebj-ti/gestao-refeitorio/commit/a7a28a9919e6c0b735f04a38c06d689654f87650))
* restringe operações de senha a contas locais e define um provedor de autenticação por conta ([cbaf0d2](https://github.com/ifpebj-ti/gestao-refeitorio/commit/cbaf0d2d79bab9687bfcb91d61a2d0c06b930760))
* restringe operações de senha a contas locais e define um provedor de autenticação por conta [#464](https://github.com/ifpebj-ti/gestao-refeitorio/issues/464) ([f7c0f6e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/f7c0f6e0309587199d0816357cc3b9ab41aff994))


### Bug Fixes

* normaliza e-mails de usuários e garante unicidade sem diferenciar maiúsculas ([11b4155](https://github.com/ifpebj-ti/gestao-refeitorio/commit/11b41557e42e31a90756829dc0375b43a241418f))
* normaliza e-mails de usuários e garante unicidade sem diferenciar maiúsculas [#468](https://github.com/ifpebj-ti/gestao-refeitorio/issues/468) ([3af554d](https://github.com/ifpebj-ti/gestao-refeitorio/commit/3af554d90aa33e37d03dac85b161100d8d7032b0))
* padroniza respostas 401 e 403 em JSON com charset UTF-8 ([8157b68](https://github.com/ifpebj-ti/gestao-refeitorio/commit/8157b68d4dd535ba3b361210904f3978ba5a82dc))
* padroniza respostas 401 e 403 em JSON com charset UTF-8 [#491](https://github.com/ifpebj-ti/gestao-refeitorio/issues/491) ([9d9cfd0](https://github.com/ifpebj-ti/gestao-refeitorio/commit/9d9cfd0e9a27f7e20c5140b1ef7f539f13b6197d))
* restringe histórico e fotos de movimentações por perfil e posse do recurso ([8e16186](https://github.com/ifpebj-ti/gestao-refeitorio/commit/8e16186cd0cba858c1f413cb0764830aa46bca47))
* restringe histórico e fotos de movimentações por perfil e posse do recurso [#474](https://github.com/ifpebj-ti/gestao-refeitorio/issues/474) ([0225f03](https://github.com/ifpebj-ti/gestao-refeitorio/commit/0225f03a7017e061c470d7cac5378a23a7042475))
* trava o produto ao registrar saída para impedir saldo negativo com saídas simultâneas [#475](https://github.com/ifpebj-ti/gestao-refeitorio/issues/475) ([7157948](https://github.com/ifpebj-ti/gestao-refeitorio/commit/71579489de5842f829badcaf11c4e97f8d00bf73))

## [0.20.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.19.0...gestao-refeitorio-v0.20.0) (2026-11-24)


### Features

* **ci:** split workflows and automate coverage badges ([bc9cff9](https://github.com/ifpebj-ti/gestao-refeitorio/commit/bc9cff90bfeb280c2528c0fc8790c2cb9bbdd91c))
* **ci:** split workflows and automate coverage badges ([59e8545](https://github.com/ifpebj-ti/gestao-refeitorio/commit/59e85454be248d7d70a9940ec75b9811cb4e23e2))
* **front:** exibe versao da aplicacao no rodape do menu lateral ([#373](https://github.com/ifpebj-ti/gestao-refeitorio/issues/373)) ([556b1a3](https://github.com/ifpebj-ti/gestao-refeitorio/commit/556b1a35b4d661c7309ff42687297f71bda06ffa))
* **front:** exibe versao da aplicacao no rodape do menu lateral ([#373](https://github.com/ifpebj-ti/gestao-refeitorio/issues/373)) ([32c62bf](https://github.com/ifpebj-ti/gestao-refeitorio/commit/32c62bfe0215b63723d18142013c1f3586485546))


### Bug Fixes

* **ci:** handle missing coverage badge branch ([fe414b0](https://github.com/ifpebj-ti/gestao-refeitorio/commit/fe414b0817bc26b1e7a6633751ad796495f3eb0a))
* **ci:** handle missing coverage badge branch ([955ead4](https://github.com/ifpebj-ti/gestao-refeitorio/commit/955ead4936cea6fe109b5cdf971e83fad7ce1648))
* **ci:** target repository in workflow dispatches ([c411fef](https://github.com/ifpebj-ti/gestao-refeitorio/commit/c411fefc1b65c69ef443da95b0de4821a45a41c3))
* **ci:** target repository in workflow dispatches ([e8f4e47](https://github.com/ifpebj-ti/gestao-refeitorio/commit/e8f4e4777316db2ac7584326c0976a5d497889de))
* **ci:** wait for edge headers to converge ([8db266b](https://github.com/ifpebj-ti/gestao-refeitorio/commit/8db266bcaec9c62899153136b93ee3f222151f4e))

## [0.19.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.18.0...gestao-refeitorio-v0.19.0) (2026-11-24)


### Features

* **security:** harden production edge controls ([ba7f05e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/ba7f05ed1ed675d840950493a0ddcb4e5f10a5d5))
* **security:** harden production edge controls ([a1fdb0b](https://github.com/ifpebj-ti/gestao-refeitorio/commit/a1fdb0b833d2e4d0f8d793f3eaa8ef0d2b951945))

## [0.18.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.17.0...gestao-refeitorio-v0.18.0) (2026-11-23)


### Features

* **devsecops:** version nginx proxy configuration ([#433](https://github.com/ifpebj-ti/gestao-refeitorio/issues/433)) ([1c5e9f5](https://github.com/ifpebj-ti/gestao-refeitorio/commit/1c5e9f5e751ffd59913a484877d25aa75310845a))
* **infra:** expose release version to backend ([5a186ab](https://github.com/ifpebj-ti/gestao-refeitorio/commit/5a186abcbbf461a174058b8cbee0056b75f3f786))
* **infra:** expose release version to backend ([#372](https://github.com/ifpebj-ti/gestao-refeitorio/issues/372)) ([c5c5339](https://github.com/ifpebj-ti/gestao-refeitorio/commit/c5c5339a5d3ac22d09c3d8a185bb58e8f14048a0))


### Bug Fixes

* **ci:** allow nginx to read ephemeral TLS certificate ([c644335](https://github.com/ifpebj-ti/gestao-refeitorio/commit/c6443355531dfd378cbe51e8350c8b10133061fa))
* **ci:** make nginx validation portable ([b4d1bbf](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b4d1bbf651b53bb9dfc30462acfe160720f66ab2))
* **ci:** pull nginx WAF image from GHCR ([4f6b574](https://github.com/ifpebj-ti/gestao-refeitorio/commit/4f6b574acf9eaa5fa8c969a065dddd4b097867a1))
* **ci:** refresh runtime packages without dropping dependency cache ([76003d2](https://github.com/ifpebj-ti/gestao-refeitorio/commit/76003d2c76d0ffe0169a5e6862f111738d6a78e5))
* **ci:** tolerate Maven Central rate limiting ([388b1e8](https://github.com/ifpebj-ti/gestao-refeitorio/commit/388b1e8a5643f67475345752bbd875eba7c4cf5f))
* **security:** harden nginx upgrade handling ([ac247b5](https://github.com/ifpebj-ti/gestao-refeitorio/commit/ac247b5e8c4408e443a19672595b366745c89ac7))
* **security:** stop forwarding HTTP upgrades ([dd54d53](https://github.com/ifpebj-ti/gestao-refeitorio/commit/dd54d5395f695b8c73debe29e539fbf24510cee4))

## [0.17.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.16.0...gestao-refeitorio-v0.17.0) (2026-11-21)


### Features

* **front:** valida limites, unicidade e período máximo em cardápio, produtos e relatórios ([#450](https://github.com/ifpebj-ti/gestao-refeitorio/issues/450), [#451](https://github.com/ifpebj-ti/gestao-refeitorio/issues/451)) ([f81c9fc](https://github.com/ifpebj-ti/gestao-refeitorio/commit/f81c9fc9c7cbbc71bc24edf079016f820c026500))

## [0.16.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.15.0...gestao-refeitorio-v0.16.0) (2026-11-20)


### Features

* **front:** implementa módulo de Gestão de Notas e Remetentes ([#415](https://github.com/ifpebj-ti/gestao-refeitorio/issues/415), [#416](https://github.com/ifpebj-ti/gestao-refeitorio/issues/416), [#417](https://github.com/ifpebj-ti/gestao-refeitorio/issues/417), [#418](https://github.com/ifpebj-ti/gestao-refeitorio/issues/418), [#419](https://github.com/ifpebj-ti/gestao-refeitorio/issues/419), [#420](https://github.com/ifpebj-ti/gestao-refeitorio/issues/420)) ([123ffd9](https://github.com/ifpebj-ti/gestao-refeitorio/commit/123ffd994cb4b5743fbfb46f8e8a260fca938ed4))

## [0.15.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.14.4...gestao-refeitorio-v0.15.0) (2026-11-20)


### Features

* **auth:** remove espelhamento do JWT no sessionStorage e prioriza cookie HttpOnly ([#422](https://github.com/ifpebj-ti/gestao-refeitorio/issues/422)) ([5eb015c](https://github.com/ifpebj-ti/gestao-refeitorio/commit/5eb015cee34dafed50eda3d51af6bd72c210f5ce))
* **front:** hardening de sessão HttpOnly, middleware SSR, CSP de produção e cache das TVs ([#422](https://github.com/ifpebj-ti/gestao-refeitorio/issues/422), [#423](https://github.com/ifpebj-ti/gestao-refeitorio/issues/423), [#427](https://github.com/ifpebj-ti/gestao-refeitorio/issues/427), [#428](https://github.com/ifpebj-ti/gestao-refeitorio/issues/428), [#429](https://github.com/ifpebj-ti/gestao-refeitorio/issues/429)) ([5f78fa2](https://github.com/ifpebj-ti/gestao-refeitorio/commit/5f78fa202c139f7c62665f2bad062a333d684b85))
* **security:** protege rotas autenticadas no servidor com middleware do Next.js ([#423](https://github.com/ifpebj-ti/gestao-refeitorio/issues/423)) ([afaf21c](https://github.com/ifpebj-ti/gestao-refeitorio/commit/afaf21c22a30d3f1eb6a2299b01c8201039ae779))
* **security:** restringe CSP em prod, corrige cache das TVs e reduz fingerprinting ([#427](https://github.com/ifpebj-ti/gestao-refeitorio/issues/427), [#428](https://github.com/ifpebj-ti/gestao-refeitorio/issues/428), [#429](https://github.com/ifpebj-ti/gestao-refeitorio/issues/429)) ([4f57d3f](https://github.com/ifpebj-ti/gestao-refeitorio/commit/4f57d3f4827728a4c7f345081a6f84fe2bb1ba28))


### Bug Fixes

* **ci:** rebuild security images without stale cache ([2b4f567](https://github.com/ifpebj-ti/gestao-refeitorio/commit/2b4f5679a1dedbfe6a1eb462890ca063a560ea57))
* **security:** documenta excecao temporaria para CVE-2026-109908 do libfontenc no trivyignore ([#428](https://github.com/ifpebj-ti/gestao-refeitorio/issues/428)) ([767ee0c](https://github.com/ifpebj-ti/gestao-refeitorio/commit/767ee0c35796a618d0055c4c66f7fa2db858b673))
* **security:** preserva marcacao esperada pelo teste de pipeline no trivyignore ([#428](https://github.com/ifpebj-ti/gestao-refeitorio/issues/428)) ([37855c1](https://github.com/ifpebj-ti/gestao-refeitorio/commit/37855c12dcca91280a1c282ecaf1dcc1fdef95e7))

## [0.14.4](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.14.3...gestao-refeitorio-v0.14.4) (2026-11-20)


### Bug Fixes

* **frontend:** use standalone production image ([c587570](https://github.com/ifpebj-ti/gestao-refeitorio/commit/c58757017340758d158b8720d6b8b594d859c319))
* **frontend:** use standalone production image ([5393876](https://github.com/ifpebj-ti/gestao-refeitorio/commit/539387642a6d9a147e8bbfbe1f5fb315f446513c))

## [0.14.3](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.14.2...gestao-refeitorio-v0.14.3) (2026-11-18)


### Bug Fixes

* **ci:** execute complete remote deploy script ([714307a](https://github.com/ifpebj-ti/gestao-refeitorio/commit/714307a55fac7efd424b5ac51faa9bb177d55caf))
* **ci:** execute complete remote deploy script ([99e9ede](https://github.com/ifpebj-ti/gestao-refeitorio/commit/99e9edeea001f6639ca2500b8d72140fcafde51b))

## [0.14.2](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.14.1...gestao-refeitorio-v0.14.2) (2026-11-18)


### Bug Fixes

* **ci:** restore coordinated frontend test stack ([bbb3721](https://github.com/ifpebj-ti/gestao-refeitorio/commit/bbb3721a95293bd4bfc3c9cd1cf4562d52c2f8b6))

## [0.14.1](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.14.0...gestao-refeitorio-v0.14.1) (2026-11-17)


### Bug Fixes

* **ci:** stabilize releases and dependency updates ([a8a3b11](https://github.com/ifpebj-ti/gestao-refeitorio/commit/a8a3b11ff395c8bb4c65d1e61eee2b9a0150d4e7))
* **deploy:** skip rollback before container switch ([bcdcc8e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/bcdcc8e8fae579813f9893a324e4c84fef0038af))

## [0.14.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.13.0...gestao-refeitorio-v0.14.0) (2026-11-17)


### Features

* adiciona consulta de notas por status, remetente e período [#292](https://github.com/ifpebj-ti/gestao-refeitorio/issues/292) ([03f47f6](https://github.com/ifpebj-ti/gestao-refeitorio/commit/03f47f6ee0e158fd572a8c92cabdb79f42c30e0e))
* adiciona consulta de notas por status, remetente e período [#292](https://github.com/ifpebj-ti/gestao-refeitorio/issues/292) ([8fdac2c](https://github.com/ifpebj-ti/gestao-refeitorio/commit/8fdac2c247d4833f7a7165faf97c9dc22d74ae78))
* emite nota local com numeração sequencial por ano [#293](https://github.com/ifpebj-ti/gestao-refeitorio/issues/293) ([0489960](https://github.com/ifpebj-ti/gestao-refeitorio/commit/0489960631a9043bde59ab0b969fc23080cfb56a))
* emite nota local com numeração sequencial por ano [#293](https://github.com/ifpebj-ti/gestao-refeitorio/issues/293) ([873699d](https://github.com/ifpebj-ti/gestao-refeitorio/commit/873699d1a197fe6284d3e9692f899a0364cc1c31))
* permite validar e cancelar nota com lock otimista [#291](https://github.com/ifpebj-ti/gestao-refeitorio/issues/291) ([9764592](https://github.com/ifpebj-ti/gestao-refeitorio/commit/976459273cc47937d6814e7481cc831f28b9a777))
* permite validar e cancelar nota com lock otimista [#291](https://github.com/ifpebj-ti/gestao-refeitorio/issues/291) ([a2aff52](https://github.com/ifpebj-ti/gestao-refeitorio/commit/a2aff525dd72f495cf1a98ca3617aefa387e7a47))

## [0.13.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.12.1...gestao-refeitorio-v0.13.0) (2026-11-11)


### Features

* adiciona agente OpenTelemetry desligado por padrão na imagem do backend [#314](https://github.com/ifpebj-ti/gestao-refeitorio/issues/314) ([a96e618](https://github.com/ifpebj-ti/gestao-refeitorio/commit/a96e618cdd06e0e8a67a9196d25a133b3b8deadf))

## [0.12.1](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.12.0...gestao-refeitorio-v0.12.1) (2026-11-11)


### Bug Fixes

* amplia health check do deploy e evita rollback incompatível com o schema [#322](https://github.com/ifpebj-ti/gestao-refeitorio/issues/322) ([b3f8c4e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b3f8c4ef26a6ef5ab883ff2ef387ec7df7c9a699))
* amplia health check do deploy e evita rollback incompatível com o schema [#322](https://github.com/ifpebj-ti/gestao-refeitorio/issues/322) ([6a99e9b](https://github.com/ifpebj-ti/gestao-refeitorio/commit/6a99e9bc85a58e2e2fb1f20b1b2f0f7e5fe61a58))

## [0.12.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.11.0...gestao-refeitorio-v0.12.0) (2026-11-11)


### Features

* adiciona login local por e-mail e senha restrito ao profile seguranca [#298](https://github.com/ifpebj-ti/gestao-refeitorio/issues/298) ([902384c](https://github.com/ifpebj-ti/gestao-refeitorio/commit/902384cc65f02a857a046a3ec0d40e0720ca0a93))
* adiciona login local por e-mail e senha restrito ao profile seguranca [#298](https://github.com/ifpebj-ti/gestao-refeitorio/issues/298) ([830c776](https://github.com/ifpebj-ti/gestao-refeitorio/commit/830c776e1c32f45b8f68487aa1cd526518d734cf))

## [0.11.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.10.0...gestao-refeitorio-v0.11.0) (2026-11-11)


### Features

* cria ADMIN inicial automaticamente na inicialização [#207](https://github.com/ifpebj-ti/gestao-refeitorio/issues/207) ([4e72de1](https://github.com/ifpebj-ti/gestao-refeitorio/commit/4e72de1fbdf947b4c26ebe2eaebcf2f2037c0ad1))
* cria ADMIN inicial automaticamente na inicialização [#207](https://github.com/ifpebj-ti/gestao-refeitorio/issues/207) ([1a15920](https://github.com/ifpebj-ti/gestao-refeitorio/commit/1a159207408c1bd28ed45b56f982f78c4c8c341a))
* **frontend:** adiciona TV do Refeitorio sem quantidades e padroniza layout das telas ([7db4030](https://github.com/ifpebj-ti/gestao-refeitorio/commit/7db403093acdb00a242bd519e417a6c4b2a2a576))
* **frontend:** adiciona TV do Refeitório sem quantidades e padroniza layout das telas ([935f5da](https://github.com/ifpebj-ti/gestao-refeitorio/commit/935f5dac5788b13cbe22f20bace17587aeba4599))
* remove usuários da V18 sem histórico vinculado [#207](https://github.com/ifpebj-ti/gestao-refeitorio/issues/207) ([84f2e28](https://github.com/ifpebj-ti/gestao-refeitorio/commit/84f2e28ddc472a316b76c88d879fb66e5ba1c795))

## [0.10.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.9.1...gestao-refeitorio-v0.10.0) (2026-11-05)


### Features

* adiciona cadastro de remetente de notas [#286](https://github.com/ifpebj-ti/gestao-refeitorio/issues/286) ([d5b8e63](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d5b8e638b0ff2e10b838254be902cad80eed227a))
* adiciona cadastro de remetente de notas [#286](https://github.com/ifpebj-ti/gestao-refeitorio/issues/286) ([c84f9c0](https://github.com/ifpebj-ti/gestao-refeitorio/commit/c84f9c0771522f68a84ac3979055883179311c33))
* adiciona listagem de entradas disponíveis para nota [#288](https://github.com/ifpebj-ti/gestao-refeitorio/issues/288) ([6a1b1ba](https://github.com/ifpebj-ti/gestao-refeitorio/commit/6a1b1ba2b74ba0765ac5d1b12501e7ae0da6769e))
* adiciona registro de nota de recebimento vinculada às entradas [#287](https://github.com/ifpebj-ti/gestao-refeitorio/issues/287) ([0d7d2d8](https://github.com/ifpebj-ti/gestao-refeitorio/commit/0d7d2d855f8af61640dc54d7df5cc77f356e9f41))


### Bug Fixes

* **frontend:** ajusta dependencia usuario no useCallback de carregarHistorico ([585c85c](https://github.com/ifpebj-ti/gestao-refeitorio/commit/585c85c8bd53662d72c745b9dfd986d42522d67f))

## [0.9.1](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.9.0...gestao-refeitorio-v0.9.1) (2026-11-04)


### Bug Fixes

* **security:** refresh backend runtime packages ([5d3ba14](https://github.com/ifpebj-ti/gestao-refeitorio/commit/5d3ba148157d4f8a4338fe98128d07af685f0469))
* **security:** remediate frontend image vulnerabilities ([42343bf](https://github.com/ifpebj-ti/gestao-refeitorio/commit/42343bfb1a7e61b5337a1bb1a597593966eae33a))

## [0.9.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.8.0...gestao-refeitorio-v0.9.0) (2026-10-28)


### Features

* **auth:** implementa armazenamento seguro de token contra mitigacao de XSS [#226](https://github.com/ifpebj-ti/gestao-refeitorio/issues/226) ([dc7e3a8](https://github.com/ifpebj-ti/gestao-refeitorio/commit/dc7e3a8e4573cd4123fe832f02dc3abd5f742a4b))
* **auth:** implementa armazenamento seguro de token contra mitigacao… ([d8984b3](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d8984b3a2dc39d69bcbeb88ff85791acc92f2c1b))
* **estoque:** valida formato e tamanho maximo de fotos de movimentac… ([03d2223](https://github.com/ifpebj-ti/gestao-refeitorio/commit/03d2223dc4b69a9a7769d96dc04f2fc7655cb207))
* **estoque:** valida formato e tamanho maximo de fotos de movimentacao [#228](https://github.com/ifpebj-ti/gestao-refeitorio/issues/228) ([fc77715](https://github.com/ifpebj-ti/gestao-refeitorio/commit/fc77715f6ba1018f46949da93583f70f0d5a6277))


### Bug Fixes

* **build:** enable Lombok processing with JDK 26 ([c2d7763](https://github.com/ifpebj-ti/gestao-refeitorio/commit/c2d77637c3a2527bb71914d8d73ffb4407c32567))
* **frontend:** atualiza lockfile para sanar vulnerabilidade critica do next [#228](https://github.com/ifpebj-ti/gestao-refeitorio/issues/228) ([317ccdf](https://github.com/ifpebj-ti/gestao-refeitorio/commit/317ccdf6c768b524df394ca388cd6eb845a961fb))
* **security:** atualiza imagem base para node:22-alpine e atualiza regras trivy [#227](https://github.com/ifpebj-ti/gestao-refeitorio/issues/227) ([7a2a6f1](https://github.com/ifpebj-ti/gestao-refeitorio/commit/7a2a6f18b095bdc6fce3eabe36db58459081b516))
* **security:** remove ferramentas npm no container final e adiciona regras trivy ([72db902](https://github.com/ifpebj-ti/gestao-refeitorio/commit/72db90210e2c6064dff22ef6630ffccb14c757a8))
* **security:** upgrade Guava to 33.7.2 ([cf99c80](https://github.com/ifpebj-ti/gestao-refeitorio/commit/cf99c80cd083383923f3ad531eece0de33ca1ea0))
* **security:** use supported Temurin 25 runtime ([7d46924](https://github.com/ifpebj-ti/gestao-refeitorio/commit/7d46924f3d2186fe7c246099d95b7a5bf5d2e488))

## [0.8.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.7.0...gestao-refeitorio-v0.8.0) (2026-10-21)


### Features

* **alertas:** sincroniza estoque minimo real e validades dos lotes ([#269](https://github.com/ifpebj-ti/gestao-refeitorio/issues/269)) ([d290dcb](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d290dcbcd97c625c0a0a4f0502298266f85b10b6))
* **alertas:** sincroniza estoque mínimo real e validades dos lotes ([#269](https://github.com/ifpebj-ti/gestao-refeitorio/issues/269)) ([30d4750](https://github.com/ifpebj-ti/gestao-refeitorio/commit/30d47501db0fc30d774bc45f381158d43e74364c))


### Bug Fixes

* **alertas:** remove imports nao utilizados de CategoriaAlimento e Calendar ([017d72e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/017d72eee9c706c64d3e228da0c72eeef519ada8))

## [0.7.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.6.0...gestao-refeitorio-v0.7.0) (2026-10-21)


### Features

* **estoque:** integra envio e exibicao de lote no registro de entrada ([#267](https://github.com/ifpebj-ti/gestao-refeitorio/issues/267)) ([76efe7a](https://github.com/ifpebj-ti/gestao-refeitorio/commit/76efe7ad1e7dc6edd8e17d1c145faf6bb97f0f67))
* **estoque:** integra envio e exibição de lote no registro de entrada ([#267](https://github.com/ifpebj-ti/gestao-refeitorio/issues/267)) ([a85719a](https://github.com/ifpebj-ti/gestao-refeitorio/commit/a85719a5100b975c2cb5f04044e6d2065c056a1f))
* persiste lote nas movimentações de entrada [#247](https://github.com/ifpebj-ti/gestao-refeitorio/issues/247) ([e7d4fa5](https://github.com/ifpebj-ti/gestao-refeitorio/commit/e7d4fa5ed0f62d54617a5f111baaa6d124f40d19))
* persiste lote nas movimentações de entrada [#247](https://github.com/ifpebj-ti/gestao-refeitorio/issues/247) ([d0a237e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d0a237e533a9d4710ddf63a8ca1f18765668aeed))


### Bug Fixes

* exige JWT_SECRET no profile prod e valida segredo na inicialização [#229](https://github.com/ifpebj-ti/gestao-refeitorio/issues/229) ([ae26286](https://github.com/ifpebj-ti/gestao-refeitorio/commit/ae26286459930fd3c25f0bc517ddfe2518c92b38))
* exige JWT_SECRET no profile prod e valida segredo na inicialização [#229](https://github.com/ifpebj-ti/gestao-refeitorio/issues/229) ([8b8c6a3](https://github.com/ifpebj-ti/gestao-refeitorio/commit/8b8c6a3452e75bb634cef573f6fb18a501707f76))
* valida assinatura binária da foto de movimentação antes de gravar [#230](https://github.com/ifpebj-ti/gestao-refeitorio/issues/230) ([a68116a](https://github.com/ifpebj-ti/gestao-refeitorio/commit/a68116aed85824404d3f4885d923ed158f619f13))
* valida assinatura binária da foto de movimentação antes de gravar [#230](https://github.com/ifpebj-ti/gestao-refeitorio/issues/230) ([cefb967](https://github.com/ifpebj-ti/gestao-refeitorio/commit/cefb967f114bd66a0cecef32cad9e557dccaa3cb))

## [0.6.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.5.0...gestao-refeitorio-v0.6.0) (2026-10-21)


### Features

* **consumo:** adiciona reconhecimento e destaque de validade fefo ([#242](https://github.com/ifpebj-ti/gestao-refeitorio/issues/242)) ([6479df2](https://github.com/ifpebj-ti/gestao-refeitorio/commit/6479df28477a4945ecf0a38fb7e5cfc127ef5fc4))
* **consumo:** ocultacao automatica de insumos com estoque zerado ([#243](https://github.com/ifpebj-ti/gestao-refeitorio/issues/243)) ([fcb6c74](https://github.com/ifpebj-ti/gestao-refeitorio/commit/fcb6c747b5a846c6507233aeda3ed9163e57fcc2))
* **consumo:** ocultação automática de insumos com estoque zerado ([#243](https://github.com/ifpebj-ti/gestao-refeitorio/issues/243)) ([0466397](https://github.com/ifpebj-ti/gestao-refeitorio/commit/0466397d37f6a2bf3d0bce2a2319713152343458))
* **consumo:** reconhecimento e priorização de insumos por validade fefo ([#242](https://github.com/ifpebj-ti/gestao-refeitorio/issues/242)) ([205df41](https://github.com/ifpebj-ti/gestao-refeitorio/commit/205df41a2399e3927ccacb4bf8fe9677291f814c))
* **estoque:** adiciona campo com selecao de unidade no registro de entrada ([#241](https://github.com/ifpebj-ti/gestao-refeitorio/issues/241)) ([6a509fd](https://github.com/ifpebj-ti/gestao-refeitorio/commit/6a509fdb76db33935cbef1d92fabbb6b4f298acd))
* **estoque:** adiciona campo com selecao de unidade no registro de entrada ([#241](https://github.com/ifpebj-ti/gestao-refeitorio/issues/241)) ([82592b9](https://github.com/ifpebj-ti/gestao-refeitorio/commit/82592b9142e249bd313e697067229327a7e45b64))
* **estoque:** permite selecionar unidade de medida na entrada inicial do insumo ([#240](https://github.com/ifpebj-ti/gestao-refeitorio/issues/240)) ([fee4751](https://github.com/ifpebj-ti/gestao-refeitorio/commit/fee47514e230558e708c118cd2c21be8e3de88a6))
* **estoque:** permite selecionar unidade de medida na entrada inicial do insumo ([#240](https://github.com/ifpebj-ti/gestao-refeitorio/issues/240)) ([7daa82e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/7daa82ee34e48822a3b0fe668bbfe38c5647aa8c))
* restringe registro de entrada de estoque ao perfil NUTRICIONISTA ([#202](https://github.com/ifpebj-ti/gestao-refeitorio/issues/202)) ([5aaa4bb](https://github.com/ifpebj-ti/gestao-refeitorio/commit/5aaa4bb8d0ecac2a569091b027d62bf06676ebb8))
* restringe registro de entrada de estoque ao perfil NUTRICIONISTA [#202](https://github.com/ifpebj-ti/gestao-refeitorio/issues/202) ([de8b647](https://github.com/ifpebj-ti/gestao-refeitorio/commit/de8b647f9ee6700372395442fff2ca563db4b734))


### Bug Fixes

* **consumo:** remove reatribuicao redundante de textoPrazo ([bd547c2](https://github.com/ifpebj-ti/gestao-refeitorio/commit/bd547c248b677a5eb40bdb12756cd2d687753e62))
* **security:** atualiza follow-redirects e regras do trivyignore ([2ada17d](https://github.com/ifpebj-ti/gestao-refeitorio/commit/2ada17d706a171b5cc9f462c0499b573ecb4c40f))
* **security:** ignora temporariamente CVE-2026-77214 do libexpat no trivy ([ea43041](https://github.com/ifpebj-ti/gestao-refeitorio/commit/ea43041752556da4ac77fbeb60f4830f1b23fb87))

## [0.5.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.4.0...gestao-refeitorio-v0.5.0) (2026-10-17)


### Features

* adiciona EmailService com SMTP configurável por variáveis de ambiente [#211](https://github.com/ifpebj-ti/gestao-refeitorio/issues/211) ([36f67e7](https://github.com/ifpebj-ti/gestao-refeitorio/commit/36f67e7a26a4077ce969de79f8045e327620b3ce))
* **consumo:** melhorar ergonomia e responsividade do stepper de quantidade no mobile ([3e09fa2](https://github.com/ifpebj-ti/gestao-refeitorio/commit/3e09fa214ab9fddbd726f9612e4853e68eb3a1f2))
* convite por e-mail no cadastro de usuário e registro do primeiro acesso ([#208](https://github.com/ifpebj-ti/gestao-refeitorio/issues/208)) ([bededf8](https://github.com/ifpebj-ti/gestao-refeitorio/commit/bededf811cc7ff4964927564ed1bfede805a2d94))
* envia alertas de estoque baixo e validade por e-mail ([#203](https://github.com/ifpebj-ti/gestao-refeitorio/issues/203)) ([721d403](https://github.com/ifpebj-ti/gestao-refeitorio/commit/721d4039ac662fcf2a4bc8758259177d57d503de))
* envia alertas de estoque baixo e validade por e-mail para nutricionistas [#203](https://github.com/ifpebj-ti/gestao-refeitorio/issues/203) ([64bf781](https://github.com/ifpebj-ti/gestao-refeitorio/commit/64bf7810c4a4da8ca177c4438e2916cc1eac6c57))
* envia convite por e-mail no cadastro de usuário e permite reenvio [#208](https://github.com/ifpebj-ti/gestao-refeitorio/issues/208) ([b3b3ee2](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b3b3ee25098e128306fb5565721d85ba1aa1b14f))
* **frontend:** modernizar tela de boas-vindas splash ([d372568](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d372568d52d4c52437cd6edad5b98812f62f278e))
* infraestrutura de envio de e-mail com SMTP configurável e Mailpit em dev ([#211](https://github.com/ifpebj-ti/gestao-refeitorio/issues/211)) ([1aedb2d](https://github.com/ifpebj-ti/gestao-refeitorio/commit/1aedb2dc3cf2a9eab3b95e2acc33dff2be628ca0))
* registra primeiro acesso do usuário no login com Google [#208](https://github.com/ifpebj-ti/gestao-refeitorio/issues/208) ([07b4600](https://github.com/ifpebj-ti/gestao-refeitorio/commit/07b4600dcd6f1c605814608e3094af203e4920ad))


### Bug Fixes

* **auth:** adiciona fallbacks de oauth e cors para ambiente de producao ([3d288a2](https://github.com/ifpebj-ti/gestao-refeitorio/commit/3d288a27e30abadc54afb773a6cd70ac962df1f0))
* **auth:** adiciona fallbacks de oauth e cors para producao duckdns ([8215291](https://github.com/ifpebj-ti/gestao-refeitorio/commit/821529188ceea9e229be7fa5f5a17d354aa486f5))
* **security:** exigir autenticacao em produtos e desabilitar swagger em prod ([#222](https://github.com/ifpebj-ti/gestao-refeitorio/issues/222)) ([30d8536](https://github.com/ifpebj-ti/gestao-refeitorio/commit/30d8536a9d67582d79c26f1361221dd22856a3ed))
* **security:** exigir autenticacao em produtos e desabilitar swagger em prod ([#222](https://github.com/ifpebj-ti/gestao-refeitorio/issues/222)) ([cd55732](https://github.com/ifpebj-ti/gestao-refeitorio/commit/cd5573214bcac411d89260671cdd9f274f9db606))

## [0.4.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.3.0...gestao-refeitorio-v0.4.0) (2026-10-14)


### Features

* adiciona alerta de estoque baixo [#148](https://github.com/ifpebj-ti/gestao-refeitorio/issues/148) ([f82b48d](https://github.com/ifpebj-ti/gestao-refeitorio/commit/f82b48d0341209dca9ba49ef5ddf5f37bd86477c))
* adiciona cadastro de cardapio com projecao de consumo [#154](https://github.com/ifpebj-ti/gestao-refeitorio/issues/154) ([bcef567](https://github.com/ifpebj-ti/gestao-refeitorio/commit/bcef5675b7f6bf9a61ade6cb6ab15e4765bdea6b))
* adiciona cadastro de data de validade na entrada [#145](https://github.com/ifpebj-ti/gestao-refeitorio/issues/145) ([ff58fff](https://github.com/ifpebj-ti/gestao-refeitorio/commit/ff58fff663a5db1f6848d77fb2f6a7b954c7b232))
* adiciona exportacao do relatorio mensal em pdf e excel [#163](https://github.com/ifpebj-ti/gestao-refeitorio/issues/163) ([7733dea](https://github.com/ifpebj-ti/gestao-refeitorio/commit/7733dea71fe0ccf9961aedc1b80d8648ae973035))
* adiciona favicon ([58fcc10](https://github.com/ifpebj-ti/gestao-refeitorio/commit/58fcc100bf348f7f0929ba2a7bdc946bb0ea6875))
* adiciona grafico de consumo por periodo [#166](https://github.com/ifpebj-ti/gestao-refeitorio/issues/166) ([5c49ab4](https://github.com/ifpebj-ti/gestao-refeitorio/commit/5c49ab453c9291edf2007339dcaaba4db31b2172))
* adiciona prioridade de alerta de validade para produtos frios [#151](https://github.com/ifpebj-ti/gestao-refeitorio/issues/151) ([36d2bad](https://github.com/ifpebj-ti/gestao-refeitorio/commit/36d2bad02a3ad74f7cbf17c64f9499da9d44069f))
* adiciona projecao de consumo de insumos por periodo [#157](https://github.com/ifpebj-ti/gestao-refeitorio/issues/157) ([61018fd](https://github.com/ifpebj-ti/gestao-refeitorio/commit/61018fd76bfc9e7b8dee44e72617f44ed73affdb))
* adiciona relatorio mensal consolidado de estoque [#160](https://github.com/ifpebj-ti/gestao-refeitorio/issues/160) ([e23a93b](https://github.com/ifpebj-ti/gestao-refeitorio/commit/e23a93bad61a9f3ba1735ad9027969cb7d8104fa))
* ajustes gerais de cardapio, consumo diario, central de alertas e migration de produtos ([8674d93](https://github.com/ifpebj-ti/gestao-refeitorio/commit/8674d93e78ad13b6316791e6a8e49c976d489313))
* **auditoria:** persiste fornecedor real no banco e conecta no modal e cadastro de insumo ([dedb0f3](https://github.com/ifpebj-ti/gestao-refeitorio/commit/dedb0f3d3101bcd49fa5d739bf067c6c3d35df1d))
* **auth:** unifica tela de login com Google, adiciona controle de ro… ([955f4c6](https://github.com/ifpebj-ti/gestao-refeitorio/commit/955f4c6cc8997fcdd3dab0594e2ee2b91b7b8aec))
* **auth:** unifica tela de login com Google, adiciona controle de rotas e restaura perfil cozinha ([871526c](https://github.com/ifpebj-ti/gestao-refeitorio/commit/871526c62076c277ce99063d0ce6a855129f1e3c))
* **cardapio:** exibição automática na tv da cozinha e simplificação do consumo diário ([53fd7dc](https://github.com/ifpebj-ti/gestao-refeitorio/commit/53fd7dc762dc7f2bf77b7da2774e06c6a1d95293))
* **cozinha:** remove acesso a tela de recebimento de mercadorias (US13) ([b84b3ac](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b84b3acadd59069d5395814e0c4c1045b48bb661))
* **cozinha:** remove acesso a tela de recebimento de mercadorias (US13) ([7c1ba8a](https://github.com/ifpebj-ti/gestao-refeitorio/commit/7c1ba8a9013eb6b2df53454a6c1024da4adad84a))
* **estoque:** auditoria com dados reais, gestão de insumos e padronização visual ([cdf0064](https://github.com/ifpebj-ti/gestao-refeitorio/commit/cdf00647d21d80c537a677caeda04bcd8f407159))
* **estoque:** integra extrato de auditoria com backend e adiciona cadastro/edicao de insumos ([8fd017f](https://github.com/ifpebj-ti/gestao-refeitorio/commit/8fd017f50bfd8ad46fc315e472f3ec72f639f525))
* **estoque:** padronizacao visual, canal agropecuaria e integracao de auditoria (closes [#173](https://github.com/ifpebj-ti/gestao-refeitorio/issues/173), closes [#174](https://github.com/ifpebj-ti/gestao-refeitorio/issues/174)) ([cc4ede0](https://github.com/ifpebj-ti/gestao-refeitorio/commit/cc4ede0ba8cbb5b05d90c05cd037346dc36c8564))
* exibicao automatica do cardapio na tv da cozinha e simplificacao do consumo diario ([333b372](https://github.com/ifpebj-ti/gestao-refeitorio/commit/333b372ceccd595cb83d8791a0617f9cda98bebe))
* **frontend:** melhorias no consumo diario, navegacao, rotas e ident… ([e10ab9f](https://github.com/ifpebj-ti/gestao-refeitorio/commit/e10ab9f7cf1693ac7af860539c3fc6310b333c63))
* **frontend:** melhorias no consumo diario, navegacao, rotas e identidade visual ([f014962](https://github.com/ifpebj-ti/gestao-refeitorio/commit/f014962f5d2dac6dbe867bc3ec6e081a286b70be))
* implementa integracao cardapio com consumo diario e mural para … ([ee75225](https://github.com/ifpebj-ti/gestao-refeitorio/commit/ee75225697425edf908871cbc9957b8c58ecc3e2))
* implementa integracao cardapio com consumo diario e mural para TV (closes [#188](https://github.com/ifpebj-ti/gestao-refeitorio/issues/188), closes [#189](https://github.com/ifpebj-ti/gestao-refeitorio/issues/189)) ([568d273](https://github.com/ifpebj-ti/gestao-refeitorio/commit/568d273410521da20480d8f58a0a29aea4ec03a3))
* melhorias no consumo diário, cardápio, estoque e transmissão de tv ([0bb5f1e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/0bb5f1ea58833cd496d705a25e8d7dc2a9bee030))
* persistencia de sessao diferenciada por perfil e expiracao segu… ([b319cf1](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b319cf1e754067736d45adb6634e66817f93ae0a))
* persistencia de sessao diferenciada por perfil e expiracao segura de jwt ([5a99383](https://github.com/ifpebj-ti/gestao-refeitorio/commit/5a99383e73c3490a78c485ff53f41af2a7c97a4f))
* **produtos:** adiciona endpoint e campo no modal para edicao do valor de referencia ([76b90ad](https://github.com/ifpebj-ti/gestao-refeitorio/commit/76b90ad838be9f2c59f2ebb1c87bbe032c9eb2be))
* **produtos:** ordena produtos em ordem alfabetica nas listagens do backend e frontend ([0ead9af](https://github.com/ifpebj-ti/gestao-refeitorio/commit/0ead9af35b4f156949f86aa6523d4d214f0c5a53))
* **relatorios:** implementa painel de relatorios e graficos integrado ao backend [#59](https://github.com/ifpebj-ti/gestao-refeitorio/issues/59) ([bfceffe](https://github.com/ifpebj-ti/gestao-refeitorio/commit/bfceffe4c0d30a70cdd1d6100e76dc8fca6b6c6c))
* **tv:** sincronizacao central do cardapio via api e protecao da rot… ([1012117](https://github.com/ifpebj-ti/gestao-refeitorio/commit/10121173a07a49462c6da2dc569b2e421d8fbad6))
* **tv:** sincronizacao central do cardapio via api e protecao da rota tv contra logout ([de89fb1](https://github.com/ifpebj-ti/gestao-refeitorio/commit/de89fb16c02f97801a8bd087a01811236b111d4f))
* **usuarios:** implementa gestao e cadastro de usuarios para admin e isola perfis ([1b1b837](https://github.com/ifpebj-ti/gestao-refeitorio/commit/1b1b8377d38ac5d66c1c6f00e700dfa764d541ee))
* **usuarios:** implementa gestao e cadastro de usuarios para admin e… ([3234624](https://github.com/ifpebj-ti/gestao-refeitorio/commit/32346248f8f4207253e1ff75d7c566f0677e682f))


### Bug Fixes

* **auth:** resolve fluxo oauth na oci e adiciona seed de usuarios ([#204](https://github.com/ifpebj-ti/gestao-refeitorio/issues/204)) ([d4b0a56](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d4b0a56466e7e116fc8028430b13b88230d694a9))
* **auth:** resolve fluxo oauth na oci e adiciona seed de usuarios ([#204](https://github.com/ifpebj-ti/gestao-refeitorio/issues/204)) ([1772974](https://github.com/ifpebj-ti/gestao-refeitorio/commit/177297416f337fca2c5c1e9566f1d9072f26ff75))
* **backend,frontend:** retrocompatibilidade dos testes de movimentacao/produtos e campos preselecionados ([9fa3528](https://github.com/ifpebj-ti/gestao-refeitorio/commit/9fa3528f7426e5ffa385cec9885b0fb16747c1f7))
* **backend:** atualiza jackson para corrigir CVEs apontadas pelo trivy ([7138c23](https://github.com/ifpebj-ti/gestao-refeitorio/commit/7138c23c15862ed936334cdf75388e6d9eeff897))
* **backend:** remove verificacao redundante de nulidade para resolver code-quality ([85e7cb0](https://github.com/ifpebj-ti/gestao-refeitorio/commit/85e7cb02a865ed376f39311daf25345a8cbe0e9e))
* **ci:** adiciona import faltante no ProdutoService e ajusta tipagem de origem no frontend ([82ef860](https://github.com/ifpebj-ti/gestao-refeitorio/commit/82ef860a3cb8078b4c10d669f74759902c530b67))
* **ci:** ajusta mock de ItemCardapioRepository nos testes e elimina RegExp nao-literal para Semgrep ([2d8a7d8](https://github.com/ifpebj-ti/gestao-refeitorio/commit/2d8a7d8aecdadc2ec307728c9568ddd56520d511))
* **ci:** align backend image with Java 21 ([c80f07e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/c80f07e0682937e0a73a2ab2f738f348e8354663))
* **ci:** isolate repository scan from Maven rate limits ([ae2e733](https://github.com/ifpebj-ti/gestao-refeitorio/commit/ae2e7336f2e39c08e2ec1623926a5f8517889d57))
* **ci:** restore compatible frontend dependency lock ([0e429d1](https://github.com/ifpebj-ti/gestao-refeitorio/commit/0e429d171c69cfc5a023dfb307d6ce76d0eaabf8))
* **ci:** support current frontend lint dependencies ([b24bf8f](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b24bf8f88ea8b8b9d9225554a92bb42a28a140a7))
* **code-quality:** resolve apontamentos do bot de code-quality (condicional redundante e variaveis nao utilizadas) ([08e6c57](https://github.com/ifpebj-ti/gestao-refeitorio/commit/08e6c57a28de0de807e5ec92e2f66833e2e47509))
* **consumo:** remove dados mockados de consumo e corrige mismatch de … ([c384865](https://github.com/ifpebj-ti/gestao-refeitorio/commit/c3848659444aa36ee113f1f137f14eeb9b47953d))
* **consumo:** remove dados mockados de consumo e corrige mismatch de hidratacao ([92d4a95](https://github.com/ifpebj-ti/gestao-refeitorio/commit/92d4a95e338dfbfd31078abd505aea23bd92d176))
* corrige UUIDs fixos dos locais de armazenamento na migration V4 ([741b026](https://github.com/ifpebj-ti/gestao-refeitorio/commit/741b026718571afa1f4ff6196d725674ac1f9134))
* **deploy:** bound SSH connection attempts ([9b50b18](https://github.com/ifpebj-ti/gestao-refeitorio/commit/9b50b18a59a57bc17da32f83c986da7c92b64074))
* **frontend:** reimporta icone X para fechamento de erros em consumo ([6125222](https://github.com/ifpebj-ti/gestao-refeitorio/commit/61252222908a5095698f16051cc0f7883647668d))
* **lint:** corrige prefer-const e limpa imports nao utilizados ([1f09dd3](https://github.com/ifpebj-ti/gestao-refeitorio/commit/1f09dd3df8618ea283ee1ea29be6aef7f6319588))
* mapeia parametro de query ausente para 400 em vez de 500 [#158](https://github.com/ifpebj-ti/gestao-refeitorio/issues/158) ([f396848](https://github.com/ifpebj-ti/gestao-refeitorio/commit/f396848bc644f9871d23b0f0e269b6ae7cf0b6d8))
* **relatorios:** ajusta painel de relatorios ([156428f](https://github.com/ifpebj-ti/gestao-refeitorio/commit/156428f1162593ed08c78685b0ed287380c17082))
* **security:** atualiza next para 16.3.8 e ignora CVE-2026-94483 no trivy ([0b9d254](https://github.com/ifpebj-ti/gestao-refeitorio/commit/0b9d2543be8ce1fdb8a5662db8582aaabd970830))
* **security:** avoid persisting checkout credentials ([2922807](https://github.com/ifpebj-ti/gestao-refeitorio/commit/29228078684d87a55ab0fa6fd44bd63e96bf0319))
* **security:** exclude git metadata from repository scan ([30f5bc1](https://github.com/ifpebj-ti/gestao-refeitorio/commit/30f5bc1a54acf21b7bcfe91b06d52884636a49ac))
* **security:** ignora temporariamente CVE-2026-93749 do source-map-js no trivy ([1dbaaf5](https://github.com/ifpebj-ti/gestao-refeitorio/commit/1dbaaf5bff0705251d3488c162843b287cd664e8))
* **security:** pin actions and harden dependabot ([bbaf12e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/bbaf12e33d277304a81a13ea5162b9381d63a6b2))
* **security:** scan resolved container dependencies ([fd05b0e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/fd05b0e93bd79375ff50c06e7ddb90a5f750cfc5))
* **security:** scope temporary base image exceptions ([625607a](https://github.com/ifpebj-ti/gestao-refeitorio/commit/625607a4f1c525c1126683fff42e8479818c2396))
* **security:** update vulnerable Jackson BOMs ([9784083](https://github.com/ifpebj-ti/gestao-refeitorio/commit/97840836f64662b8e1fb8c13d970989aff41551d))
* torna origem do CORS configurável por APP_URL_FRONTEND [#209](https://github.com/ifpebj-ti/gestao-refeitorio/issues/209) ([b8881d6](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b8881d672df6f72f8e64fb0f5b3ef6598d4043b4))
* torna origem do CORS configurável por variável de ambiente ([#209](https://github.com/ifpebj-ti/gestao-refeitorio/issues/209)) ([a0f319a](https://github.com/ifpebj-ti/gestao-refeitorio/commit/a0f319a42c1b7e8bdaeebd7d8fa5d8aa710ae2ce))

## [0.3.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.2.0...gestao-refeitorio-v0.3.0) (2026-09-24)


### Features

* **cardapio:** implementa interface de visualizacao e gestao de cardapio semanal ([c834741](https://github.com/ifpebj-ti/gestao-refeitorio/commit/c834741b2f2f455525e40dd3030fc96219dba081))
* **cardapio:** interface de visualização e gestão de cardápio semanal ([#58](https://github.com/ifpebj-ti/gestao-refeitorio/issues/58)) ([086cd19](https://github.com/ifpebj-ti/gestao-refeitorio/commit/086cd1959ff76b5bcb00d5fb7c1dddee531401ac))
* **cozinha:** implementa tela de recebimento e conferência de insumos ([6a21581](https://github.com/ifpebj-ti/gestao-refeitorio/commit/6a21581b1e621bd0fc049dbb0a05a181c6b8ebb9))
* **cozinha:** tela de registro de consumo diário e validação de saldo ([#55](https://github.com/ifpebj-ti/gestao-refeitorio/issues/55)) ([3b7b3e9](https://github.com/ifpebj-ti/gestao-refeitorio/commit/3b7b3e9c8bd4b44337896446e5d0248a180d37e0))
* **estoque:** central de alertas de estoque baixo e controle de validade ([#57](https://github.com/ifpebj-ti/gestao-refeitorio/issues/57)) ([a4ef314](https://github.com/ifpebj-ti/gestao-refeitorio/commit/a4ef3145ddb97249f443340773cc1c0396bf9b11))
* implementa splash screen de seleção de perfil e corrige layout condicional ([50e716d](https://github.com/ifpebj-ti/gestao-refeitorio/commit/50e716ddaa088f3a6787678b7f11b9dd31c8e7d9))
* melhorar responsividade mobile com cards e realizar limpeza de codigo ([cba868f](https://github.com/ifpebj-ti/gestao-refeitorio/commit/cba868f335bc773fc0429de979f075f46c0d2cf8))


### Bug Fixes

* ajustes de responsividade mobile com cards e limpeza geral de código ([1edaf4b](https://github.com/ifpebj-ti/gestao-refeitorio/commit/1edaf4b8db6a865621a6f8ae53ba2f8468277f7e))

## [0.2.0](https://github.com/ifpebj-ti/gestao-refeitorio/compare/gestao-refeitorio-v0.1.0...gestao-refeitorio-v0.2.0) (2026-09-22)


### Features

* adiciona anexar e consultar foto de movimentacao via multipart [#88](https://github.com/ifpebj-ti/gestao-refeitorio/issues/88) ([d8f6bd3](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d8f6bd3d2ec3a90b38d387f6d65b720b88641173))
* adiciona cadastro de produto com DTO, validacao e interface de service [#74](https://github.com/ifpebj-ti/gestao-refeitorio/issues/74) ([14cd28a](https://github.com/ifpebj-ti/gestao-refeitorio/commit/14cd28a855cc6a529213b557807ed1d7b95bec04))
* adiciona consulta de saldo total e por local do produto [#94](https://github.com/ifpebj-ti/gestao-refeitorio/issues/94) ([3da4ef8](https://github.com/ifpebj-ti/gestao-refeitorio/commit/3da4ef8bf47ed3c44f11ebbbf7b577f71e999dbe))
* adiciona edicao de unidade de medida via DTO com rastreabilidade em log [#77](https://github.com/ifpebj-ti/gestao-refeitorio/issues/77) ([aae683b](https://github.com/ifpebj-ti/gestao-refeitorio/commit/aae683bb894058aa8ecbcfdb09f8d6ba6670b8f6))
* adiciona filtro por categoria na listagem de produtos [#80](https://github.com/ifpebj-ti/gestao-refeitorio/issues/80) ([9964d0e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/9964d0e3ff47f621296638ffa7a83a0b86c27ca2))
* adiciona historico de movimentacoes do produto [#97](https://github.com/ifpebj-ti/gestao-refeitorio/issues/97) ([dd96418](https://github.com/ifpebj-ti/gestao-refeitorio/commit/dd96418b850783c44cc23dc0b6213ab49bb76db1))
* adiciona registro de entrada de produto via POST /api/movimentacoes/entrada [#84](https://github.com/ifpebj-ti/gestao-refeitorio/issues/84) ([a6d836c](https://github.com/ifpebj-ti/gestao-refeitorio/commit/a6d836c960173b5fdf256b626f12cf4e91521f74))
* adiciona registro de saida de produto com tipoSaida [#91](https://github.com/ifpebj-ti/gestao-refeitorio/issues/91) ([c8b953d](https://github.com/ifpebj-ti/gestao-refeitorio/commit/c8b953dc2a88a6671adc8e0cd5367e6d969c29e0))
* adiciona testes automatizados da edicao de unidade de medida [#78](https://github.com/ifpebj-ti/gestao-refeitorio/issues/78) ([60363eb](https://github.com/ifpebj-ti/gestao-refeitorio/commit/60363eb1b1d5d560e98743a4d8f55847c3391583))
* adiciona testes automatizados de anexar e consultar foto de movimentacao [#89](https://github.com/ifpebj-ti/gestao-refeitorio/issues/89) ([ff3a615](https://github.com/ifpebj-ti/gestao-refeitorio/commit/ff3a615b1b2b9b7ffe364259d2eac868ff1fc326))
* adiciona testes automatizados do cadastro de produto [#75](https://github.com/ifpebj-ti/gestao-refeitorio/issues/75) ([afb0631](https://github.com/ifpebj-ti/gestao-refeitorio/commit/afb0631534092d456041e448bbf10b438289e317))
* adiciona testes automatizados do filtro de produtos por categoria [#81](https://github.com/ifpebj-ti/gestao-refeitorio/issues/81) ([e27f531](https://github.com/ifpebj-ti/gestao-refeitorio/commit/e27f531121b4579493ddd7caaa0e2cd4ea528059))
* adiciona testes automatizados do LocalArmazenamentoRepository [#85](https://github.com/ifpebj-ti/gestao-refeitorio/issues/85) ([d3c8f8a](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d3c8f8a03adc9c2e1c54da884611091efc48b6b4))
* adiciona testes automatizados do registro de entrada de produto [#86](https://github.com/ifpebj-ti/gestao-refeitorio/issues/86) ([6d02ea1](https://github.com/ifpebj-ti/gestao-refeitorio/commit/6d02ea12b02d49f596b14d92adc351c0047a72e1))
* adiciona testes automatizados do registro de saida de produto [#92](https://github.com/ifpebj-ti/gestao-refeitorio/issues/92) ([b9c0843](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b9c0843bc54884ebd238c3eca39ebb57b445c2d7))
* adicionar cadastro, edicao e desativacao de usuarios pelo admin [#71](https://github.com/ifpebj-ti/gestao-refeitorio/issues/71) ([2418e0b](https://github.com/ifpebj-ti/gestao-refeitorio/commit/2418e0b442b5402abad203bf7c367618c29db745))
* **auth:** integra autenticacao via google oauth2 e jwt (closes [#11](https://github.com/ifpebj-ti/gestao-refeitorio/issues/11), closes [#53](https://github.com/ifpebj-ti/gestao-refeitorio/issues/53)) ([b497b57](https://github.com/ifpebj-ti/gestao-refeitorio/commit/b497b57d442d0618039ee7f81b1f13e6c18a4af1))
* **auth:** integração completa de autenticação com Google OAuth2 e JWT (US01) ([0c0f923](https://github.com/ifpebj-ti/gestao-refeitorio/commit/0c0f923823e0bf510466c9236313b69868be7334))
* endpoint GET /api/auth/me para o frontend restaurar o perfil autenticado refs [#68](https://github.com/ifpebj-ti/gestao-refeitorio/issues/68) ([75df4a2](https://github.com/ifpebj-ti/gestao-refeitorio/commit/75df4a22266e3b829ad4a79eaef37c24d07b335e))
* endpoint POST /api/auth/google para login via Google OAuth2 [#62](https://github.com/ifpebj-ti/gestao-refeitorio/issues/62) ([d8b0617](https://github.com/ifpebj-ti/gestao-refeitorio/commit/d8b0617ce23ef9db8b4443d60e483e3ee6bc1040))
* **estoque:** finaliza tela de inventario e integra historico de auditoria com backend ([409d10c](https://github.com/ifpebj-ti/gestao-refeitorio/commit/409d10c286ca883ff2f8a714564e5cceae812176))
* **estoque:** integra inventario e historico de auditoria com o backend ([#54](https://github.com/ifpebj-ti/gestao-refeitorio/issues/54)) ([1c69af9](https://github.com/ifpebj-ti/gestao-refeitorio/commit/1c69af9554995000909783e03ae6e7eb42a6e515))
* exceções de autenticação e tratamento no GlobalExceptionHandler [#62](https://github.com/ifpebj-ti/gestao-refeitorio/issues/62) ([34f54bf](https://github.com/ifpebj-ti/gestao-refeitorio/commit/34f54bfc80cc52e3835ce530ae1de1a687db9228))
* move foto de Movimentacao para tabela separada MovimentacaoFoto [#88](https://github.com/ifpebj-ti/gestao-refeitorio/issues/88) ([66ce602](https://github.com/ifpebj-ti/gestao-refeitorio/commit/66ce602d3ecd07fb650154c5177e0ab81f5b2eff))
* move origem de Produto para Movimentacao e adiciona local/valor [#84](https://github.com/ifpebj-ti/gestao-refeitorio/issues/84) ([8cafcde](https://github.com/ifpebj-ti/gestao-refeitorio/commit/8cafcde01af709b5e91fe083b14ff5b7590ecf1b))
* **produtos:** integra catalogo de inventario com api e adiciona seed flyway de 58 itens ([#54](https://github.com/ifpebj-ti/gestao-refeitorio/issues/54)) ([586fa3c](https://github.com/ifpebj-ti/gestao-refeitorio/commit/586fa3cbb4359167f2e0d586fb171273d03b1b81))
* RBAC de perfis (E1) ([a299b93](https://github.com/ifpebj-ti/gestao-refeitorio/commit/a299b93597e756a0bb461d43d043b33f55526d7b))
* tratar AccessDeniedException do PreAuthorize como 403 com log de auditoria refs [#68](https://github.com/ifpebj-ti/gestao-refeitorio/issues/68) ([fdc6778](https://github.com/ifpebj-ti/gestao-refeitorio/commit/fdc6778d6d462f77f7bcfee4bd0ac8a0bf0907aa))
* validador do id_token do Google (GoogleIdTokenVerifier) [#62](https://github.com/ifpebj-ti/gestao-refeitorio/issues/62) ([4384cb3](https://github.com/ifpebj-ti/gestao-refeitorio/commit/4384cb390c34a1843f27f145501e3008bfc14bbf))


### Bug Fixes

* adapta backend e frontend para Spring Boot 4 e React 19 ([66c09a7](https://github.com/ifpebj-ti/gestao-refeitorio/commit/66c09a7641548588ca8101bc55a5e6c405df1962))
* adiciona AuthenticationEntryPoint para retornar 401 em requisicao nao autenticada [#68](https://github.com/ifpebj-ti/gestao-refeitorio/issues/68) ([cbfdf88](https://github.com/ifpebj-ti/gestao-refeitorio/commit/cbfdf880e3aeddb72262c4adf13c0ef528ba9958))
* ajusta asercao desatualizada de POST /api/produtos para 201 [#75](https://github.com/ifpebj-ti/gestao-refeitorio/issues/75) ([0ffe7eb](https://github.com/ifpebj-ti/gestao-refeitorio/commit/0ffe7ebe0a6d03fa8aa92b88fd418618a8c8b032))
* ajusta coluna origem de produtos para opcional [#74](https://github.com/ifpebj-ti/gestao-refeitorio/issues/74) ([992f9d0](https://github.com/ifpebj-ti/gestao-refeitorio/commit/992f9d0f8077859594223e23fa3cc8bb37e9f2b9))
* ajusta declaração de service antes dos serviços em si ([7dd742e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/7dd742ebd7e17db643cfdffb6e529c5801c4276f))
* **ci:** align backend image with Java 21 ([33be4ea](https://github.com/ifpebj-ti/gestao-refeitorio/commit/33be4eabc339b2ff700717ce49dfae5fb1da02b9))
* **ci:** restore migrations and remove duplicate CodeQL ([6d5f3ce](https://github.com/ifpebj-ti/gestao-refeitorio/commit/6d5f3cec90170966d1b30411452beb76e52d88eb))
* **ci:** unblock develop deployment pipeline ([13c90e4](https://github.com/ifpebj-ti/gestao-refeitorio/commit/13c90e464236b2a64aeedba53baafb94036c4616))
* **ci:** unblock develop deployment pipeline ([dad4b8e](https://github.com/ifpebj-ti/gestao-refeitorio/commit/dad4b8e1573ecf22fac854a977e8e122b44e65e8))
* corrige pacote AutoConfigureTestDatabase e adiciona starter jdbc-test ([13d1b5d](https://github.com/ifpebj-ti/gestao-refeitorio/commit/13d1b5d46c31b567ee1a3e82b78e372f7ac17fd2))
* **docker:** corrige usuarios nao-root nos dockerfiles e versoes de teste no pom ([e28d9b6](https://github.com/ifpebj-ti/gestao-refeitorio/commit/e28d9b66c4c26ada6ba27aa11ff470323577a6a4))
* **estoque:** resolve falha silenciosa no registro de entradas e corrige chamadas da API ([ef126ad](https://github.com/ifpebj-ti/gestao-refeitorio/commit/ef126adb7b434a33a62ec86db62976bd0fa6f29e))
* **frontend:** consolida alteracoes da tela de inventario ([f3d33e1](https://github.com/ifpebj-ti/gestao-refeitorio/commit/f3d33e1386909972d28b1c8863ebc884f7cc84e4))
* **frontend:** regenera package-lock limpo e alinha dependencias ([7b3ea0c](https://github.com/ifpebj-ti/gestao-refeitorio/commit/7b3ea0c326c074c67f4c6dee3a0d440f3de8fb8f))
* JwtAuthFilter não autentica usuário desativado [#62](https://github.com/ifpebj-ti/gestao-refeitorio/issues/62) ([6444f2b](https://github.com/ifpebj-ti/gestao-refeitorio/commit/6444f2b14fc1b908f530f97c2320cf6eba3aa1eb))
* regenera package-lock.json sincronizado com package.json ([ba65dcb](https://github.com/ifpebj-ti/gestao-refeitorio/commit/ba65dcbeacf362dcd7c199d77c0fbd55a149fe6d))
* remove caractere '&gt;' indevido ([5bfd2d9](https://github.com/ifpebj-ti/gestao-refeitorio/commit/5bfd2d933f4394bba76bd9e73be57d72a5587afd))
* remove caractere '&gt;' indevido ([16eb5c3](https://github.com/ifpebj-ti/gestao-refeitorio/commit/16eb5c30a17235e69665ff0f7e1d7f8b739b8151))
* restringe permitAll a /api/auth/google, nao a todo /api/auth/** refs [#68](https://github.com/ifpebj-ti/gestao-refeitorio/issues/68) ([ae217bb](https://github.com/ifpebj-ti/gestao-refeitorio/commit/ae217bbccf7aa1724710bea6e32e41c141685a43))
