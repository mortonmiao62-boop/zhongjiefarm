-- =====================================================================
-- 安全加固迁移脚本（对已存在的库执行，非破坏性：不改结构、不清数据）
-- 作用：把明文/旧密码升级为 BCrypt 哈希，配合后端 PasswordUtil 校验
-- 用法：在已建好的 zhongjie_farm 库上执行本文件（或复制下面两条 UPDATE 执行）
-- =====================================================================
USE zhongjie_farm;

-- 管理员 admin 登录密码保持 admin123（BCrypt）
UPDATE admin_info
   SET login_pass = '$2a$10$yeic/z3kAPupuA3dzgzDsejX7FzPLNph2j1N1pgNT3clP4jpOJIsq'
 WHERE login_account = 'admin';

-- 存量农户密码原为明文 '123456' 的统一升级（其余自定义密码按需单独处理）
UPDATE farmer_user
   SET login_pass = '$2a$10$R6Ovhypv3rb204Qz2cs7seFXY2WEje/kquXIxYhs/mSYkJJI/sU6q'
 WHERE login_pass = '123456';

-- 校验结果（应全部以 $2a$ 开头）
SELECT login_account, login_pass FROM admin_info;
SELECT farmer_id, phone, login_pass FROM farmer_user;
