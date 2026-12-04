# Privacidade

Os dados de estudo, as refeições, as preferências e os rótulos ficam no armazenamento privado do aplicativo. O catálogo inicial contém modelos de porção editáveis. O app inicia sem conta e funciona em modo avião. O seletor do Android permite importar um rótulo ou backup local e exportar um backup. O arquivo de backup contém dados pessoais em texto legível, e o aplicativo pede confirmação antes de restaurar. A escuta usa clipes embarcados, voz local ou texto.

O manifesto declara `allowBackup=false` e `fullBackupContent=false`. Nos Androids com regras de extração, o XML exclui arquivos, banco de dados, preferências e os demais domínios de armazenamento aplicáveis tanto de `cloud-backup` quanto de `device-transfer`. O SQLiteOpenHelper usa o domínio excluído de banco. A preferência de tema herdada da 1.0 usa o domínio excluído de preferências. O manifesto da aplicação não solicita `android.permission.INTERNET`.

O comando **Apagar meus dados locais**, no Perfil, pede confirmação e aciona a limpeza de dados da aplicação pelo Android. A chave debug pertence ao ambiente de compilação e deve permanecer privada.
