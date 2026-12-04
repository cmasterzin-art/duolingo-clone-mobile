# Privacidade

Os dados de estudo, as refeições, as preferências e os rótulos ficam no armazenamento privado do aplicativo. O catálogo inicial contém modelos de porção editáveis. O app inicia sem conta e funciona em modo avião. O único acesso externo opcional durante o uso é a leitura de um documento local selecionado no Android. A escuta verifica a disponibilidade de uma voz local e oferece texto.

O manifesto declara `allowBackup=false` e `fullBackupContent=false`. Nos Androids com regras de extração, o XML exclui arquivos, banco de dados, preferências e os demais domínios de armazenamento aplicáveis tanto de `cloud-backup` quanto de `device-transfer`. SQLiteOpenHelper e SharedPreferences usam os domínios excluídos. O manifesto da aplicação não solicita `android.permission.INTERNET`.

O comando **Apagar meus dados locais**, no Perfil, pede confirmação e aciona a limpeza de dados da aplicação pelo Android. A chave debug pertence ao ambiente de compilação e deve permanecer privada.
