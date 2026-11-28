# French and Spanish legal texts. DRAFT translations: have them reviewed by a professional legal
# translator before launch (Québec requires a French version of equal value).
# Placeholders: {VERSION} {OWNER} {CONTACT} {MIN_AGE}. Variants: lines between [android]…[/android]
# and [ios]…[/ios] are kept only for that platform.

TERMS_FR = """Conditions d'utilisation de Ironcue (version {VERSION}). ÉBAUCHE, en attente de révision juridique.

1. Qui nous sommes. Ironcue est fourni par {OWNER} (« nous »). Contact : {CONTACT}.

2. Admissibilité. Vous devez avoir au moins {MIN_AGE} ans pour utiliser Ironcue.

3. Ce qu'est Ironcue. Ironcue est un journal et un planificateur d'entraînement qui suggère des exercices, des séries, des répétitions et des charges selon les renseignements que vous entrez. Il est fourni uniquement à des fins générales de conditionnement physique et d'information. Ce n'est pas un instrument médical et il ne fournit aucun conseil, diagnostic ou traitement médical, de physiothérapie ou de nutrition.

4. Votre responsabilité. Vous êtes responsable de décider si, comment et combien vous vous entraînez. Consultez un médecin avant de commencer ou de modifier un programme d'exercice. Les suggestions de l'application sont des estimations qui peuvent être inexactes dans votre cas; faites preuve de jugement, commencez prudemment, utilisez une bonne technique et de l'équipement de sécurité, et arrêtez si vous ressentez de la douleur ou un malaise.

5. Risques. L'exercice physique, y compris la musculation, comporte des risques inhérents de blessure, de maladie et, dans de rares cas, de décès. En utilisant Ironcue, vous reconnaissez ces risques et choisissez de vous entraîner volontairement.

6. Limitation de responsabilité. Dans toute la mesure permise par la loi applicable, Ironcue est fourni « tel quel », sans garantie d'aucune sorte, et nous ne sommes pas responsables des dommages indirects, accessoires ou consécutifs découlant de votre utilisation de l'application. Rien dans les présentes conditions n'exclut ni ne limite une responsabilité qui ne peut être exclue ou limitée en vertu de la loi applicable (y compris, au Québec, la responsabilité pour le préjudice corporel ou moral causé à autrui, et les droits des consommateurs prévus par la Loi sur la protection du consommateur).

7. Vos données. La façon dont nous traitons vos renseignements est décrite dans la Politique de confidentialité.

8. Modifications. Nous pouvons mettre à jour ces conditions. Si les changements sont importants, l'application vous demandera de les accepter de nouveau.

9. Droit applicable. Les présentes conditions sont régies par les lois de la province de Québec et les lois fédérales du Canada qui s'y appliquent, sans limiter les droits de protection du consommateur dont vous bénéficiez là où vous habitez."""

PRIVACY_FR = """Politique de confidentialité de Ironcue (version {VERSION}). ÉBAUCHE, en attente de révision juridique.

Responsable : {OWNER}, contact {CONTACT} (personne responsable de la protection des renseignements personnels).

Ce que Ironcue conserve, et où. Tout ce que vous entrez reste sur votre téléphone, dans l'espace privé de l'application :
- Votre profil d'entraînement (objectif, expérience, jours d'entraînement, équipement, unités et, si vous le souhaitez, sexe, âge et poids corporel).
- Vos entraînements, séries, répétitions, charges et niveaux d'effort.
- Vos commentaires « trop lourd / trop léger » sur les charges suggérées.
Les zones du corps que vous choisissez d'éviter pour une séance ne sont gardées en mémoire que pour cette séance et ne sont jamais enregistrées.
- Le fait que vous ayez rempli le questionnaire de santé et accepté ces conditions (pas vos réponses individuelles).

Sans compte, rien de ce que vous enregistrez ne quitte votre téléphone. Nous ne vendons pas vos données, n'affichons pas de publicité et n'utilisons aucun outil d'analyse ou de suivi.

[android]Connexion Google (facultative). Vous pouvez utiliser Ironcue sans compte. Si vous vous connectez avec Google, Google transmet votre nom, votre adresse courriel et votre photo de profil à l'application. L'application envoie le jeton de connexion de Google à notre serveur (api.ironcue.app), qui le vérifie auprès de Google et crée votre compte Ironcue. Le serveur conserve votre nom, votre adresse courriel, l'identifiant de votre compte Google et un registre de chaque connexion (date, expiration et modèle du téléphone; la clé de connexion n'est conservée que sous forme hachée). Sauvegarde (activée lorsque vous êtes connecté; désactivez-la dans Compte → Sauvegarde) : l'application sauvegarde votre profil d'entraînement (y compris le sexe, l'âge et le poids si vous les avez indiqués), vos entraînements, vos programmes et exercices personnels, votre journal corporel, vos commentaires sur les charges et la liste de ce que vous avez supprimé, afin de pouvoir les restaurer sur un téléphone neuf ou après réinstallation. Elle ne sert à rien d'autre. Désactiver la sauvegarde arrête les nouvelles sauvegardes; supprimer votre compte efface ce qui est conservé. Les réponses au questionnaire de santé, les données de Santé Connect, les réglages de notification et votre photo de profil ne sont pas sauvegardés. Le serveur est hébergé pour nous par Cloudflare, et ces données peuvent être conservées à l'extérieur du Québec et du Canada, notamment aux États-Unis. Les connexions expirent après 180 jours; votre compte est conservé jusqu'à ce que vous le supprimiez. La politique de confidentialité de Google s'applique à votre compte Google.[/android][ios]Connexion avec Apple (facultative). Si vous vous connectez avec Apple, Apple transmet un identifiant d'utilisateur et, si vous le choisissez, votre nom et votre adresse courriel (qui peut être une adresse de relais privée). L'application les envoie, avec le jeton de connexion d'Apple, à notre serveur (api.ironcue.app), qui vérifie le jeton auprès d'Apple et crée votre compte Ironcue : il conserve votre nom, votre adresse courriel, l'identifiant Apple de votre compte et un registre de chaque connexion. Le serveur est hébergé pour nous par Cloudflare, et ces données peuvent être conservées à l'extérieur du Québec et du Canada, notamment aux États-Unis. La politique de confidentialité d'Apple s'applique à votre compte Apple.[/ios]

Achats. Ironcue Pro est vendu par [android]Google Play[/android][ios]l'App Store[/ios], qui traite le paiement; nous ne voyons jamais vos données de carte. [android]Si vous êtes connecté, l'application envoie le jeton de l'achat à notre serveur, qui le vérifie auprès de Google Play et conserve l'état et la date de fin de l'abonnement avec votre compte, pour que Pro fonctionne aussi sur vos autres téléphones.[/android][ios]Si vous êtes connecté, l'application demande aussi à notre serveur si votre compte Ironcue a Pro (par exemple, acheté sur Android).[/ios]

Partenaires et équipes d'entraînement (facultatif). Vous pouvez vous entraîner avec un partenaire, ou avec une équipe de jusqu'à 6 personnes si la personne propriétaire de l'équipe a Ironcue Pro. Vous rejoignez une équipe avec un lien ou un code d'invitation valable 7 jours. Chaque membre voit le nom des autres, un résumé de chaque entraînement terminé pendant qu'ils font partie de l'équipe (titre, date, durée, nombre de séries, poids total soulevé, meilleure série par exercice et nouveaux records) et l'objectif hebdomadaire de l'équipe. Votre journal corporel, votre profil d'entraînement et vos renseignements de santé ne sont jamais partagés. Si vous vous entraînez ensemble en direct, les séries que vous enregistrez (exercice, numéro de série, charge et répétitions), les temps de repos, la fin de séance et les encouragements sont envoyés aux autres participants en temps réel; ils ne sont conservés sur notre serveur que pour cette séance et sont effacés automatiquement dans les 12 heures. Si votre équipe synchronise ses programmes, les jours d'entraînement communs et la répartition sont conservés avec l'équipe. Pour le duel équitable, votre téléphone envoie un score mensuel (votre progression moyenne en %, le nombre d'exercices comparés et d'entraînements), pas vos charges. Vous pouvez quitter l'équipe en tout temps dans l'onglet Ensemble, et la personne propriétaire peut retirer des membres; quitter l'équipe ou en être retiré supprime vos résumés et scores partagés, et une équipe réduite à une personne est fermée. Si la personne propriétaire part, le membre le plus ancien devient propriétaire.

Estimations sur l'appareil. Les suggestions de charge de départ sont calculées sur votre téléphone par un petit modèle construit à partir de résultats publics et anonymes de compétitions de dynamophilie (OpenPowerlifting). Vos données ne sont envoyées nulle part pour ce calcul.

Vos choix et vos droits. Vous pouvez consulter et modifier vos renseignements dans les réglages. Vous pouvez supprimer en tout temps tout ce que Ironcue conserve avec Réglages → Supprimer toutes mes données, ce qui vous déconnecte aussi. La désinstallation de l'application les supprime également. Vous pouvez télécharger en tout temps une copie de vos entraînements avec Compte → Exporter mes entraînements (CSV). Les images de résumé d'entraînement ne sont créées et partagées que lorsque vous touchez Partager, et ne vont qu'à l'application que vous choisissez. Vous pouvez nous écrire à {CONTACT} pour exercer vos droits d'accès, de rectification ou de suppression prévus par la loi applicable (y compris la Loi sur la protection des renseignements personnels dans le secteur privé du Québec).

Sécurité. Les données sont conservées dans l'espace privé de l'application, que les autres applications ne peuvent pas lire. [android]Les échanges avec notre serveur sont chiffrés (HTTPS). Les sauvegardes Android que vous activez peuvent inclure les données de l'application, selon les conditions de Google; votre connexion n'y est jamais incluse. Pour supprimer votre compte Ironcue, utilisez l'option de suppression de l'application (elle supprime aussi le compte et sa sauvegarde sur notre serveur) ou écrivez-nous à {CONTACT}; la désinstallation seule ne supprime pas le compte.[/android][ios]Les sauvegardes iCloud ou sur ordinateur que vous activez peuvent inclure les données de l'application, selon les conditions d'Apple.[/ios]

Enfants. Ironcue ne s'adresse pas aux personnes de moins de {MIN_AGE} ans.

Modifications. Nous mettrons cette politique à jour si nos pratiques changent (par exemple, si une sauvegarde infonuagique est ajoutée) et vous demanderons de la consulter dans l'application."""

TERMS_ES = """Condiciones de uso de Ironcue (versión {VERSION}). BORRADOR, pendiente de revisión legal.

1. Quiénes somos. Ironcue es ofrecido por {OWNER} («nosotros»). Contacto: {CONTACT}.

2. Requisitos. Debes tener al menos {MIN_AGE} años para usar Ironcue.

3. Qué es Ironcue. Ironcue es un registro y planificador de entrenamiento que sugiere ejercicios, series, repeticiones y pesos según la información que introduces. Se ofrece solo con fines generales de acondicionamiento físico e información. No es un dispositivo médico y no proporciona asesoramiento, diagnóstico ni tratamiento médico, de fisioterapia o de nutrición.

4. Tu responsabilidad. Eres responsable de decidir si entrenas, cómo y cuánto. Consulta a un médico antes de empezar o cambiar un programa de ejercicio. Las sugerencias de la aplicación son estimaciones que pueden no ser exactas para ti; usa tu propio criterio, empieza con prudencia, utiliza una buena técnica y equipo de seguridad, y detente si sientes dolor o malestar.

5. Riesgos. El ejercicio físico, incluido el entrenamiento de fuerza, conlleva riesgos inherentes de lesión, enfermedad y, en casos poco frecuentes, muerte. Al usar Ironcue, reconoces estos riesgos y eliges entrenar voluntariamente.

6. Limitación de responsabilidad. En la máxima medida permitida por la ley aplicable, Ironcue se ofrece «tal cual», sin garantías de ningún tipo, y no somos responsables de daños indirectos, incidentales o consecuentes derivados del uso de la aplicación. Nada en estas condiciones excluye ni limita una responsabilidad que no pueda excluirse o limitarse según la ley aplicable (incluida, en Quebec, la responsabilidad por daños corporales o morales causados a otra persona y los derechos de los consumidores previstos en la Ley de protección del consumidor).

7. Tus datos. La forma en que tratamos tu información se describe en la Política de privacidad.

8. Cambios. Podemos actualizar estas condiciones. Si los cambios son importantes, la aplicación te pedirá que las aceptes de nuevo.

9. Ley aplicable. Estas condiciones se rigen por las leyes de la provincia de Quebec y las leyes federales de Canadá aplicables en ella, sin limitar los derechos de protección del consumidor que tengas donde vives."""

PRIVACY_ES = """Política de privacidad de Ironcue (versión {VERSION}). BORRADOR, pendiente de revisión legal.

Responsable: {OWNER}, contacto {CONTACT} (persona responsable de la protección de la información personal).

Qué guarda Ironcue y dónde. Todo lo que introduces se queda en tu teléfono, en el almacenamiento privado de la aplicación:
- Tu perfil de entrenamiento (objetivo, experiencia, días de entrenamiento, equipo, unidades y, si quieres, sexo, edad y peso corporal).
- Tus entrenamientos, series, repeticiones, pesos y niveles de esfuerzo.
- Tus valoraciones «demasiado pesado / demasiado ligero» sobre los pesos sugeridos.
Las zonas del cuerpo que eliges evitar en una sesión solo se guardan en memoria durante esa sesión y nunca se almacenan.
- Si completaste el cuestionario de salud y aceptaste estas condiciones (no tus respuestas individuales).

Sin cuenta, nada de lo que registras sale de tu teléfono. No vendemos tus datos, no mostramos anuncios y no usamos herramientas de análisis ni de seguimiento.

[android]Inicio de sesión con Google (opcional). Puedes usar Ironcue sin cuenta. Si inicias sesión con Google, Google comparte tu nombre, dirección de correo y foto de perfil con la aplicación. La aplicación envía el token de inicio de sesión de Google a nuestro servidor (api.ironcue.app), que lo verifica con Google y crea tu cuenta de Ironcue. El servidor guarda tu nombre, tu correo, el identificador de tu cuenta de Google y un registro de cada inicio de sesión (fecha, caducidad y modelo del teléfono; la clave de sesión solo se guarda cifrada con hash). Copia de seguridad (activada mientras tienes la sesión iniciada; desactívala en Cuenta → Copia de seguridad): la aplicación guarda una copia de tu perfil de entrenamiento (incluidos sexo, edad y peso si los indicaste), tus entrenamientos, tus programas y ejercicios propios, tu registro corporal, tus comentarios sobre los pesos y una lista de lo que borraste, para que puedas restaurarlos en un teléfono nuevo o tras reinstalar. No se usa para nada más. Desactivarla detiene las nuevas copias; eliminar tu cuenta borra lo guardado. Las respuestas del cuestionario de salud, los datos de Health Connect, los ajustes de notificaciones y tu foto de perfil no se copian. Cloudflare aloja el servidor por nosotros, y estos datos pueden guardarse fuera de Quebec y de Canadá, incluso en Estados Unidos. Los inicios de sesión caducan a los 180 días; tu cuenta se conserva hasta que la elimines. La política de privacidad de Google se aplica a tu cuenta de Google.[/android][ios]Iniciar sesión con Apple (opcional). Si inicias sesión con Apple, Apple comparte un identificador de usuario y, si lo eliges, tu nombre y dirección de correo (que puede ser una dirección de reenvío privada). La aplicación los envía, junto con el token de inicio de sesión de Apple, a nuestro servidor (api.ironcue.app), que lo verifica con Apple y crea tu cuenta de Ironcue: guarda tu nombre, tu correo, el identificador de Apple de tu cuenta y un registro de cada inicio de sesión. Cloudflare aloja el servidor por nosotros, y estos datos pueden guardarse fuera de Quebec y de Canadá, incluso en Estados Unidos. La política de privacidad de Apple se aplica a tu cuenta de Apple.[/ios]

Compras. Ironcue Pro se vende a través de [android]Google Play[/android][ios]la App Store[/ios], que procesa el pago; nunca vemos los datos de tu tarjeta. [android]Si tienes la sesión iniciada, la aplicación envía el token de la compra a nuestro servidor, que lo verifica con Google Play y guarda el estado y la fecha de fin de la suscripción con tu cuenta, para que Pro funcione también en tus otros teléfonos.[/android][ios]Si tienes la sesión iniciada, la aplicación también pregunta a nuestro servidor si tu cuenta de Ironcue tiene Pro (por ejemplo, comprado en Android).[/ios]

Compañeros y equipos de entrenamiento (opcional). Puedes entrenar con un compañero, o con un equipo de hasta 6 personas si quien lo creó tiene Ironcue Pro. Te unes con un enlace o código de invitación válido durante 7 días. Cada miembro ve el nombre de los demás, un resumen de cada entrenamiento que terminen mientras estén en el equipo (título, fecha, duración, número de series, peso total levantado, mejor serie por ejercicio y nuevos récords) y el objetivo semanal del equipo. Tu registro corporal, tu perfil de entrenamiento y tu información de salud nunca se comparten. Si entrenáis juntos en directo, las series que registras (ejercicio, número de serie, peso y repeticiones), los descansos, el final y los ánimos se envían a los demás participantes al momento; solo se guardan en nuestro servidor durante esa sesión y se borran automáticamente en 12 horas. Si vuestro equipo sincroniza programas, los días de entrenamiento comunes y la división se guardan con el equipo. Para el duelo justo, tu teléfono envía una puntuación mensual (tu mejora media en %, cuántos ejercicios se compararon y cuántos entrenamientos hiciste), no tus pesos. Puedes salir del equipo cuando quieras en la pestaña Juntos, y quien lo creó puede quitar miembros; salir o ser quitado borra tus resúmenes y puntuaciones compartidos, y un equipo que se queda con una persona se cierra. Si quien lo creó se va, el miembro más antiguo pasa a ser el propietario.

Estimaciones en el dispositivo. Las sugerencias de peso inicial se calculan en tu teléfono con un pequeño modelo creado a partir de resultados públicos y anónimos de competiciones de powerlifting (OpenPowerlifting). Tus datos no se envían a ningún sitio para ello.

Tus opciones y derechos. Puedes ver y cambiar tu información en Ajustes. Puedes borrar en cualquier momento todo lo que guarda Ironcue con Ajustes → Borrar todos mis datos, lo que también cierra tu sesión. Desinstalar la aplicación también los elimina. Puedes descargar una copia de tus entrenamientos en cualquier momento con Cuenta → Exportar mis entrenamientos (CSV). Las imágenes de resumen de entrenamiento solo se crean y comparten cuando tocas Compartir, y solo van a la aplicación que elijas. Puedes escribirnos a {CONTACT} para ejercer tus derechos de acceso, rectificación o supresión según la ley aplicable (incluida la Ley sobre la protección de la información personal en el sector privado de Quebec).

Seguridad. Los datos se guardan en el almacenamiento privado de la aplicación, que otras aplicaciones no pueden leer. [android]Las conexiones con nuestro servidor están cifradas (HTTPS). Las copias de seguridad de Android que actives pueden incluir datos de la aplicación, según las condiciones de Google; tu inicio de sesión nunca se incluye. Para eliminar tu cuenta de Ironcue, usa la opción de borrado de la aplicación (también elimina la cuenta y su copia en nuestro servidor) o escríbenos a {CONTACT}; desinstalar la aplicación no elimina la cuenta.[/android][ios]Las copias de seguridad de iCloud o del ordenador que actives pueden incluir datos de la aplicación, según las condiciones de Apple.[/ios]

Menores. Ironcue no está dirigido a personas menores de {MIN_AGE} años.

Cambios. Actualizaremos esta política si cambian nuestras prácticas (por ejemplo, si se añade una copia de seguridad en la nube) y te pediremos que la revises en la aplicación."""
