/**
 * 账号管理：用户列表、运维资质审核、角色分配、账号启停与校园认证信息展示
 */
window.views = window.views || {};

window.views.users = function () {
    return api('/api/users?pageNum=1&pageSize=50').then(function (page) {
        var rows = page.records.map(function (u) {
            var roleText = u.role === 2 ? '<span class="tag">管理员</span>'
                : u.role === 1 ? '<span class="tag warn">运维人员</span>'
                    : '<span class="tag gray">普通用户</span>';

            var campusVerified = u.campusAuthStatus === 'VERIFIED';
            var campusTag = (campusVerified
                ? '<span class="tag ok">已认证</span>'
                : '<span class="tag gray">未认证</span>')
                + ' <button class="small" onclick="assignCampus(' + u.id + ')">设置</button>'
                + (campusVerified ? ' <button class="small danger" onclick="clearCampus(' + u.id + ')">清除</button>' : '');
            var typeText = u.campusType === 'STUDENT' ? '学生'
                : u.campusType === 'TEACHER' ? '教职工' : '-';
            var noText = u.campusNoMasked ? esc(u.campusNoMasked) : '-';
            var statusOn = u.status === 1;
            var statusTag = statusOn
                ? '<span class="tag ok">启用</span>'
                : '<span class="tag warn">停用</span>';

            return [
                u.id, esc(u.username), esc(u.phone), roleText,
                campusTag, typeText, noText,
                '¥' + (u.balance === null || u.balance === undefined ? '0.00' : u.balance),
                statusTag + ' <button class="small ' + (statusOn ? 'danger' : 'success') + '" onclick="toggleUserStatus(' + u.id + ',' + (statusOn ? 0 : 1) + ')">' + (statusOn ? '停用' : '启用') + '</button>',
                '<select id="role_' + u.id + '" style="width:110px">'
                + '<option value="0"' + (u.role === 0 ? ' selected' : '') + '>普通用户</option>'
                + '<option value="1"' + (u.role === 1 ? ' selected' : '') + '>运维人员</option>'
                + '<option value="2"' + (u.role === 2 ? ' selected' : '') + '>管理员</option>'
                + '</select> '
                + '<button class="small success" onclick="updateRole(' + u.id + ')">保存</button>'
            ];
        });
        return '<div class="card"><h3>账号管理（分配角色、校园认证信息、账号启停）</h3>'
            + tableHtml(['ID', '用户名', '手机号', '当前角色', '校园认证', '身份类型', '学号/工号', '账户余额', '账号状态', '设置角色'], rows)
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

function toggleUserStatus(id, status) {
    api('/api/users/' + id + '/status?status=' + status, 'PUT').then(function () {
        alert(status === 1 ? '账号已启用' : '账号已停用');
        render();
    }).catch(function () { });
}

function assignCampus(id) {
    var name = prompt('校园身份 - 姓名：');
    if (name === null) return;
    var campusNo = prompt('校园身份 - 学号/工号：');
    if (campusNo === null) return;
    var campusType = prompt('校园身份 - 类型：输入 STUDENT（学生）或 TEACHER（教职工）');
    if (campusType === null) return;
    campusType = (campusType || '').trim().toUpperCase();
    if (campusType !== 'STUDENT' && campusType !== 'TEACHER') {
        alert('类型只能填写 STUDENT 或 TEACHER');
        return;
    }
    api('/api/users/' + id + '/campus', 'PUT', {
        name: (name || '').trim(),
        campusNo: (campusNo || '').trim(),
        campusType: campusType
    }).then(function () {
        alert('校园身份已设置，该账号可直接用车');
        render();
    }).catch(function () { });
}

function clearCampus(id) {
    if (!confirm('确定清除该账号的校园身份认证吗？清除后该账号无法骑车。')) return;
    api('/api/users/' + id + '/campus', 'PUT', { name: '', campusNo: '', campusType: '' }).then(function () {
        alert('已清除校园身份认证');
        render();
    }).catch(function () { });
}
