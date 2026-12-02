--liquibase formatted sql

--changeset telesoin:224-echanges-entre-intervenants
--comment Addenda 1, Q35 (Devis 10.1, 8.4, 8.6; ADR-0182) : échanges sécurisés entre intervenants et avec les partenaires admis — fils de groupe d'équipe, transverses et à deux, messages à versions, suppressions qui gardent la place, accusés, réactions, pièces analysées, appels de fil.
--
-- Le module de communication ne lit ni les tables de l'organisation ni celles des partenaires : equipe_id et
-- partenaire_id sont des identifiants opaques, sans clé étrangère (les modules s'activent séparément). Aucune table
-- ne nomme un usager : un échange n'est pas versé au dossier; elles partent avec l'établissement, à l'export comme à la
-- destruction de fin de contrat. Le texte des messages ne figure qu'ici, jamais au journal.
create table fil_d_echange (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    nature         varchar(16)   not null check (nature in ('EQUIPE', 'TRANSVERSE', 'A_DEUX')),
    nom            varchar(80),
    equipe_id      uuid,
    cree_par       varchar(128)  not null,
    cree_le        timestamp     not null,
    constraint uq_fil_d_echange_equipe unique (etablissement, equipe_id),
    constraint ck_fil_d_echange_composition check (
        (nature = 'EQUIPE' and equipe_id is not null and nom is not null)
        or (nature = 'TRANSVERSE' and equipe_id is null and nom is not null)
        or (nature = 'A_DEUX' and equipe_id is null and nom is null))
);

comment on table fil_d_echange is 'Fil d''échanges entre intervenants (addenda 1, Q35; ADR-0182) : le groupe d''une équipe (ses membres suivent l''organisation), un groupe transverse (composé par ses modérateurs) ou un fil à deux. En ajout seul.';
comment on column fil_d_echange.identifiant is 'Identifiant du fil.';
comment on column fil_d_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fil_d_echange.nature is 'EQUIPE, TRANSVERSE ou A_DEUX : la règle de composition du fil.';
comment on column fil_d_echange.nom is 'Nom du groupe (80 caractères au plus); NULL pour un fil à deux, nommé par l''autre personne.';
comment on column fil_d_echange.equipe_id is 'Équipe dont c''est le groupe (equipe.identifiant), identifiant opaque; un seul fil par équipe; NULL hors groupe d''équipe.';
comment on column fil_d_echange.cree_par is 'Compte qui a créé le fil; « systeme » pour le groupe d''une équipe, ouvert à sa première lecture.';
comment on column fil_d_echange.cree_le is 'Instant de la création (UTC).';

create table participation_a_un_fil (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    fil_id         uuid          not null references fil_d_echange (identifiant),
    compte         varchar(128)  not null,
    role           varchar(16)   not null check (role in ('MEMBRE', 'MODERATEUR')),
    partenaire_id  uuid,
    depuis         timestamp     not null,
    constraint ck_participation_partenaire_membre check (partenaire_id is null or role = 'MEMBRE')
);
create index ix_participation_a_un_fil_compte on participation_a_un_fil (etablissement, compte);
create index ix_participation_a_un_fil_fil on participation_a_un_fil (fil_id);

comment on table participation_a_un_fil is 'Participation datée d''un compte à un groupe transverse ou à un fil à deux (ADR-0182) : on ne lit que ce qui a été écrit pendant qu''on participait. Les membres d''un groupe d''équipe n''y sont pas : ils viennent de l''organisation. En ajout seul.';
comment on column participation_a_un_fil.identifiant is 'Identifiant de la participation.';
comment on column participation_a_un_fil.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column participation_a_un_fil.fil_id is 'Fil auquel le compte participe (fil_d_echange.identifiant).';
comment on column participation_a_un_fil.compte is 'Compte qui participe.';
comment on column participation_a_un_fil.role is 'MEMBRE ou MODERATEUR; un changement de rôle clôt la participation et en ouvre une autre au même instant.';
comment on column participation_a_un_fil.partenaire_id is 'Partenaire au nom duquel ce compte participe (partenaire.identifiant), identifiant opaque; NULL pour une personne de l''établissement. Un partenaire n''est jamais modérateur.';
comment on column participation_a_un_fil.depuis is 'Début de la participation (UTC), compris.';

create table fin_de_participation_a_un_fil (
    participation_id  uuid          primary key references participation_a_un_fil (identifiant),
    etablissement     varchar(32)   not null references etablissement (code),
    fil_id            uuid          not null references fil_d_echange (identifiant),
    jusqua            timestamp     not null
);

comment on table fin_de_participation_a_un_fil is 'Fin d''une participation, une fois (ADR-0182) : la personne a quitté le groupe, en a été retirée par un modérateur, ou a changé de rôle. En ajout seul.';
comment on column fin_de_participation_a_un_fil.participation_id is 'Participation close (participation_a_un_fil.identifiant).';
comment on column fin_de_participation_a_un_fil.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fin_de_participation_a_un_fil.fil_id is 'Fil de la participation (fil_d_echange.identifiant).';
comment on column fin_de_participation_a_un_fil.jusqua is 'Fin de la participation (UTC), comprise.';

create table archivage_de_fil_d_echange (
    fil_id         uuid          primary key references fil_d_echange (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    archive_par    varchar(128)  not null,
    archive_le     timestamp     not null
);

comment on table archivage_de_fil_d_echange is 'Archivage d''un fil, une fois (ADR-0182) : il se relit, il ne s''écrit plus; un fil à deux archivé ne se rouvre pas, un nouveau naît. En ajout seul.';
comment on column archivage_de_fil_d_echange.fil_id is 'Fil archivé (fil_d_echange.identifiant).';
comment on column archivage_de_fil_d_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column archivage_de_fil_d_echange.archive_par is 'Compte qui a archivé : un modérateur du groupe, ou l''une des deux personnes du fil à deux.';
comment on column archivage_de_fil_d_echange.archive_le is 'Instant de l''archivage (UTC).';

create table message_d_echange (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    fil_id         uuid          not null references fil_d_echange (identifiant),
    auteur         varchar(128)  not null,
    prive_a        varchar(128),
    repond_a       uuid,
    envoye_le      timestamp     not null
);
create index ix_message_d_echange_fil on message_d_echange (fil_id, envoye_le);

comment on table message_d_echange is 'Message d''un fil d''échanges (ADR-0182); son texte est dans ses versions. En ajout seul.';
comment on column message_d_echange.identifiant is 'Identifiant du message.';
comment on column message_d_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column message_d_echange.fil_id is 'Fil du message (fil_d_echange.identifiant).';
comment on column message_d_echange.auteur is 'Compte qui a écrit le message.';
comment on column message_d_echange.prive_a is 'Seul destinataire d''une réponse privée; NULL : tout le fil.';
comment on column message_d_echange.repond_a is 'Message du même fil auquel celui-ci répond (message_d_echange.identifiant); NULL : aucun.';
comment on column message_d_echange.envoye_le is 'Instant de l''envoi (UTC).';

create table version_de_message_d_echange (
    message_id     uuid           not null references message_d_echange (identifiant),
    numero         integer        not null check (numero > 0),
    etablissement  varchar(32)    not null references etablissement (code),
    texte          varchar(4000)  not null,
    ecrite_le      timestamp      not null,
    primary key (message_id, numero)
);

comment on table version_de_message_d_echange is 'Versions du texte d''un message (ADR-0182) : la première à l''envoi, une de plus à chaque modification par l''auteur; les précédentes restent. En ajout seul.';
comment on column version_de_message_d_echange.message_id is 'Message (message_d_echange.identifiant).';
comment on column version_de_message_d_echange.numero is 'Rang de la version, à partir de 1; le plus grand est le texte en vigueur.';
comment on column version_de_message_d_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column version_de_message_d_echange.texte is 'Texte de cette version (4 000 caractères au plus); vide pour un message qui ne porte que des pièces.';
comment on column version_de_message_d_echange.ecrite_le is 'Instant où cette version a été écrite (UTC).';

create table suppression_de_message_d_echange (
    message_id     uuid          primary key references message_d_echange (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    supprime_par   varchar(128)  not null,
    supprime_le    timestamp     not null
);

comment on table suppression_de_message_d_echange is 'Suppression d''un message, une fois (ADR-0182) : il garde sa place dans le fil, « supprimé par … le … »; son texte, ses pièces et ses réactions ne se servent plus. En ajout seul.';
comment on column suppression_de_message_d_echange.message_id is 'Message supprimé (message_d_echange.identifiant).';
comment on column suppression_de_message_d_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column suppression_de_message_d_echange.supprime_par is 'Compte qui a supprimé : l''auteur, ou un modérateur du groupe.';
comment on column suppression_de_message_d_echange.supprime_le is 'Instant de la suppression (UTC).';

create table piece_d_echange (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    message_id     uuid          not null references message_d_echange (identifiant),
    nom            varchar(200)  not null,
    format         varchar(16)   not null check (format in ('PDF', 'PNG', 'JPEG', 'TEXTE')),
    taille         bigint        not null check (taille > 0 and taille <= 10485760),
    empreinte      varchar(64)   not null,
    verdict_antivirus varchar(16) not null check (verdict_antivirus in ('SAIN', 'NON_ANALYSE'))
);
create index ix_piece_d_echange_message on piece_d_echange (message_id);

comment on table piece_d_echange is 'Pièce jointe à un message d''échange (ADR-0182) : sa description; le contenu, chiffré par la clé de l''établissement, est à l''entrepôt des documents. Analysée par l''antivirus avant toute écriture; jamais versée au dossier par l''échange. En ajout seul.';
comment on column piece_d_echange.identifiant is 'Identifiant de la pièce, clé de son contenu à l''entrepôt.';
comment on column piece_d_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column piece_d_echange.message_id is 'Message qui porte la pièce (message_d_echange.identifiant).';
comment on column piece_d_echange.nom is 'Nom d''origine du fichier, sans chemin (200 caractères au plus).';
comment on column piece_d_echange.format is 'PDF, PNG, JPEG ou TEXTE, reconnu au contenu et non au nom.';
comment on column piece_d_echange.taille is 'Taille du contenu en octets, 10 Mio au plus.';
comment on column piece_d_echange.empreinte is 'Empreinte SHA-256 du contenu en clair, en hexadécimal, revérifiée à chaque lecture.';
comment on column piece_d_echange.verdict_antivirus is 'Verdict de l''antivirus : SAIN, ou NON_ANALYSE si la règle de la plateforme admet le fichier en le signalant. Une menace n''entre jamais.';

create table accuse_de_message_d_echange (
    message_id     uuid          not null references message_d_echange (identifiant),
    compte         varchar(128)  not null,
    lu             boolean       not null,
    etablissement  varchar(32)   not null references etablissement (code),
    fil_id         uuid          not null references fil_d_echange (identifiant),
    accuse_le      timestamp     not null,
    primary key (message_id, compte, lu)
);
create index ix_accuse_de_message_d_echange_fil on accuse_de_message_d_echange (fil_id);

comment on table accuse_de_message_d_echange is 'Accusés d''un message (ADR-0182) : reçu à la relève des avis, lu à l''ouverture du fil; chacun une fois par compte. En ajout seul.';
comment on column accuse_de_message_d_echange.message_id is 'Message accusé (message_d_echange.identifiant).';
comment on column accuse_de_message_d_echange.compte is 'Compte qui a reçu ou lu le message.';
comment on column accuse_de_message_d_echange.lu is 'Faux : reçu; vrai : lu. Une lecture vaut réception.';
comment on column accuse_de_message_d_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column accuse_de_message_d_echange.fil_id is 'Fil du message (fil_d_echange.identifiant).';
comment on column accuse_de_message_d_echange.accuse_le is 'Instant de l''accusé (UTC).';

create table reaction_a_un_echange (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    fil_id         uuid          not null references fil_d_echange (identifiant),
    message_id     uuid          not null references message_d_echange (identifiant),
    compte         varchar(128)  not null,
    reaction       varchar(16)   not null check (reaction in ('POUCE', 'FAIT', 'MERCI', 'REGARDE')),
    posee          boolean       not null,
    geste_le       timestamp     not null
);
create index ix_reaction_a_un_echange_fil on reaction_a_un_echange (fil_id);

comment on table reaction_a_un_echange is 'Gestes de réaction sur un message (ADR-0182) : un ensemble fermé; la même réaction posée deux fois se retire. La réaction en vigueur est le dernier geste. En ajout seul.';
comment on column reaction_a_un_echange.identifiant is 'Identifiant du geste.';
comment on column reaction_a_un_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column reaction_a_un_echange.fil_id is 'Fil du message (fil_d_echange.identifiant).';
comment on column reaction_a_un_echange.message_id is 'Message visé (message_d_echange.identifiant).';
comment on column reaction_a_un_echange.compte is 'Compte qui réagit.';
comment on column reaction_a_un_echange.reaction is 'POUCE, FAIT, MERCI ou REGARDE.';
comment on column reaction_a_un_echange.posee is 'Vrai : la réaction est posée; faux : elle est retirée.';
comment on column reaction_a_un_echange.geste_le is 'Instant du geste (UTC).';

create table appel_de_fil (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    fil_id         uuid          not null references fil_d_echange (identifiant),
    lance_par      varchar(128)  not null,
    lance_le       timestamp     not null,
    avec_video     boolean       not null,
    etat           varchar(16)   not null check (etat in ('SONNE', 'EN_COURS', 'TERMINE', 'MANQUE')),
    debute_le      timestamp,
    termine_le     timestamp
);
create index ix_appel_de_fil_fil on appel_de_fil (fil_id, etat);

comment on table appel_de_fil is 'Appel audio ou vidéo lancé depuis un fil d''échanges, à deux ou de groupe (ADR-0182) : la session seulement — rien n''est enregistré. Son état change tant qu''il vit.';
comment on column appel_de_fil.identifiant is 'Identifiant de l''appel; la salle du serveur média en dérive, opaque.';
comment on column appel_de_fil.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column appel_de_fil.fil_id is 'Fil depuis lequel l''appel a été lancé (fil_d_echange.identifiant).';
comment on column appel_de_fil.lance_par is 'Compte qui a lancé l''appel; il y entre d''office.';
comment on column appel_de_fil.lance_le is 'Instant du lancement (UTC).';
comment on column appel_de_fil.avec_video is 'Vrai si l''appel est lancé avec l''image.';
comment on column appel_de_fil.etat is 'SONNE, EN_COURS, TERMINE (le dernier présent est parti) ou MANQUE (personne n''a rejoint).';
comment on column appel_de_fil.debute_le is 'Arrivée de la deuxième personne (UTC); NULL si personne n''a rejoint.';
comment on column appel_de_fil.termine_le is 'Fin de l''appel (UTC); NULL tant qu''il vit.';

create table invite_a_un_appel_de_fil (
    appel_id       uuid          not null references appel_de_fil (identifiant),
    compte         varchar(128)  not null,
    etablissement  varchar(32)   not null references etablissement (code),
    etat           varchar(16)   not null check (etat in ('INVITE', 'PRESENT', 'PARTI', 'IGNORE')),
    rejoint_le     timestamp,
    parti_le       timestamp,
    primary key (appel_id, compte)
);

comment on table invite_a_un_appel_de_fil is 'Personnes invitées à un appel de fil, et où chacune en est (ADR-0182).';
comment on column invite_a_un_appel_de_fil.appel_id is 'Appel (appel_de_fil.identifiant).';
comment on column invite_a_un_appel_de_fil.compte is 'Compte invité : les participants du fil au lancement.';
comment on column invite_a_un_appel_de_fil.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column invite_a_un_appel_de_fil.etat is 'INVITE (l''appel lui sonne), PRESENT, PARTI ou IGNORE.';
comment on column invite_a_un_appel_de_fil.rejoint_le is 'Dernière entrée dans l''appel (UTC); NULL si jamais entrée.';
comment on column invite_a_un_appel_de_fil.parti_le is 'Dernière sortie de l''appel (UTC); NULL si encore présente ou jamais entrée.';

--changeset telesoin:224-echanges-entre-intervenants-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Addenda 1, Q35 (ADR-0182) : fils, participations, archivages, messages, versions, suppressions, pièces, accusés et réactions en ajout seul; seule la destruction de fin de contrat de l'établissement les efface (aucune ligne ne nomme un usager). Les appels de fil changent d'état tant qu'ils vivent. Toutes les tables cloisonnées par établissement (ADR-0090).
create function echanges_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and destruction_de_fin_de_contrat_en_cours(old.etablissement) then
        return old;
    end if;
    raise exception 'Les échanges entre intervenants sont en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;
comment on function echanges_en_ajout_seul() is 'Verrou en ajout seul des échanges entre intervenants (ADR-0182) : seule la destruction de fin de contrat de l''établissement efface leurs lignes.';

do $$
declare
    nom text;
begin
    foreach nom in array array['fil_d_echange', 'participation_a_un_fil', 'fin_de_participation_a_un_fil',
            'archivage_de_fil_d_echange', 'message_d_echange', 'version_de_message_d_echange',
            'suppression_de_message_d_echange', 'piece_d_echange', 'accuse_de_message_d_echange',
            'reaction_a_un_echange']
    loop
        execute format('create trigger %I before update or delete on %I for each row '
                       'execute function echanges_en_ajout_seul()', nom || '_ajout_seul', nom);
        execute format('create trigger %I before truncate on %I for each statement '
                       'execute function echanges_en_ajout_seul()', nom || '_sans_troncature', nom);
    end loop;
end
$$;

select telesoin_cloisonner('fil_d_echange');
select telesoin_cloisonner('participation_a_un_fil');
select telesoin_cloisonner('fin_de_participation_a_un_fil');
select telesoin_cloisonner('archivage_de_fil_d_echange');
select telesoin_cloisonner('message_d_echange');
select telesoin_cloisonner('version_de_message_d_echange');
select telesoin_cloisonner('suppression_de_message_d_echange');
select telesoin_cloisonner('piece_d_echange');
select telesoin_cloisonner('accuse_de_message_d_echange');
select telesoin_cloisonner('reaction_a_un_echange');
select telesoin_cloisonner('appel_de_fil');
select telesoin_cloisonner('invite_a_un_appel_de_fil');
