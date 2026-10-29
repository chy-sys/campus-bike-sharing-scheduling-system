/**
 * 账号管理：用户列表、运维资质审核与角色分配
 */
window.views = window.views || {};

window.views.users = function () {
    return api('/api/users?pageNum=1&pageSize=50').then(function (page) {
        var rows = page.records.map(function (u) {
            var roleText = u.role === 2 ? '<span class="tag">管理员</span>'
                : u.role === 1 ? '<span class="tag warn">运维人员</span>'
                    : '<span class="tag gray">普通用户</span>';
            return [
                u.id, esc(u.username), esc(u.phone), roleText,
                '¥' + (u.balance === null ? '0.00' : u.balance),
                '<select id="role_' + u.id + '" style="width:110px">'
                + '<option value="0"' + (u.role === 0 ? ' selected' : '') + '>普通用户</option>'
                + '<option value="1"' + (u.role === 1 ? ' selected' : '') + '>运维人员</option>'
                + '<option value="2"' + (u.role === 2 ? ' selected' : '') + '>管理员</option>'
                + '</select> '
                + '<button class="small success" onclick="updateRole(' + u.id + ')">保存</button>'
            ];
        });
        return '<div class="card"><h3>账号管理（审核运维资质、分配角色）</h3>'
            + tableHtml(['ID', '用户名', '手机号', '当前角色', '账户余额', '设置角色'], rows)
            + '</div>';
    });
};

function updateRole(id) {
    var role = parseInt(document.getElementById('role_' + id).value, 10);
    api('/api/users/' + id + '/role?role=' + role, 'PUT').then(function () {
        alert('角色已更新');
        render();
    }).catch(function () { });
}
