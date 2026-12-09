-- Les utilisateurs de démonstration utilisent tous le mot de passe : password
-- Ce hash a été généré avec BCryptPasswordEncoder (Spring Security).
UPDATE auth.app_users
SET password_hash = '$2a$10$bShauSWD93MaKGS7yYCVK.FRAOp.l.pcAocYnN8xWQjXOYbOkYLDe'
WHERE email IN (
    'admin@acme.ma', 'dispatch@acme.ma', 'driver1@acme.ma', 'driver2@acme.ma',
    'admin@globex.ma', 'dispatch@globex.ma', 'driver1@globex.ma', 'driver2@globex.ma'
);
