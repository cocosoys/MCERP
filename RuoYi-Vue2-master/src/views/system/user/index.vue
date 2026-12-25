<template>
  <div class="app-container">
      <div class="content-inner">
        <el-form :model="queryParams" ref="queryForm" size="small" :inline="true" v-show="showSearch" label-width="68px">
          <el-form-item label="用户名称" prop="userName">
            <el-input v-model="queryParams.userName" placeholder="请输入用户名称" clearable style="width: 240px" @keyup.enter.native="handleQuery" />
          </el-form-item>
          <el-form-item label="手机号码" prop="phonenumber">
            <el-input v-model="queryParams.phonenumber" placeholder="请输入手机号码" clearable style="width: 240px" @keyup.enter.native="handleQuery" />
          </el-form-item>
          <el-form-item label="状态" prop="status">
            <el-select v-model="queryParams.status" placeholder="用户状态" clearable style="width: 240px">
              <el-option v-for="dict in dict.type.sys_normal_disable" :key="dict.value" :label="dict.label" :value="dict.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="创建时间">
            <el-date-picker v-model="dateRange" style="width: 240px" value-format="yyyy-MM-dd" type="daterange" range-separator="-" start-placeholder="开始日期" end-placeholder="结束日期"></el-date-picker>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="el-icon-search" size="mini" @click="handleQuery">搜索</el-button>
            <el-button icon="el-icon-refresh" size="mini" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <el-row :gutter="10" class="mb8">
          <el-col :span="1.5">
            <el-button type="primary" plain icon="el-icon-plus" size="mini" @click="handleAdd" v-hasPermi="['mcerp:system:user:add']">新增</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-button type="success" plain icon="el-icon-edit" size="mini" :disabled="single" @click="handleUpdate" v-hasPermi="['mcerp:system:user:edit']">修改</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-tooltip :disabled="!selectionContainsSelf" content="选中项包含当前登录账号，不能删除" placement="top">
              <span style="display:inline-block;margin-left:10px" v-hasPermi="['mcerp:system:user:remove']">
                <el-button type="danger" plain icon="el-icon-delete" size="mini" :disabled="multiple || selectionContainsSelf" @click="handleDelete">删除</el-button>
              </span>
            </el-tooltip>
          </el-col>
          <right-toolbar :showSearch.sync="showSearch" @queryTable="getList" :columns="columns"></right-toolbar>
        </el-row>

        <el-table v-loading="loading" :data="userList" @selection-change="handleSelectionChange">
          <el-table-column type="selection" width="50" align="center" />
          <el-table-column label="用户编号" align="center" key="userId" prop="userId" v-if="columns.userId.visible" />
          <el-table-column label="用户名称" align="center" key="userName" v-if="columns.userName.visible" :show-overflow-tooltip="true">
            <template slot-scope="scope">
              <a class="link-type" style="cursor:pointer" @click="handleViewData(scope.row)">{{ scope.row.userName }}</a>
            </template>
          </el-table-column>
          <el-table-column label="用户昵称" align="center" key="nickName" prop="nickName" v-if="columns.nickName.visible" :show-overflow-tooltip="true" />
          <el-table-column label="手机号码" align="center" key="phonenumber" prop="phonenumber" v-if="columns.phonenumber.visible" width="120" />
          <el-table-column label="状态" align="center" key="status" v-if="columns.status.visible">
            <template slot-scope="scope">
              <el-switch v-model="scope.row.status" active-value="0" inactive-value="1" @change="handleStatusChange(scope.row)"></el-switch>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" align="center" prop="createTime" v-if="columns.createTime.visible" width="160">
            <template slot-scope="scope">
              <span>{{ parseTime(scope.row.createTime) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" align="center" width="160" class-name="small-padding fixed-width">
            <template slot-scope="scope">
              <el-button size="mini" type="text" icon="el-icon-edit" @click="handleUpdate(scope.row)" v-hasPermi="['mcerp:system:user:edit']">修改</el-button>
              <el-tooltip :disabled="!isCurrentUser(scope.row)" content="不能删除当前登录账号" placement="top">
                <span style="display:inline-block;margin-left:10px" v-hasPermi="['mcerp:system:user:remove']">
                  <el-button size="mini" type="text" icon="el-icon-delete" :disabled="isCurrentUser(scope.row)" @click="handleDelete(scope.row)">删除</el-button>
                </span>
              </el-tooltip>
              <el-dropdown size="mini" @command="(command) => handleCommand(command, scope.row)" v-hasPermi="['mcerp:system:user:resetPwd', 'mcerp:system:user:edit']">
                <el-button size="mini" type="text" icon="el-icon-d-arrow-right">更多</el-button>
                <el-dropdown-menu slot="dropdown">
                  <el-dropdown-item command="handleAuthPerm" icon="el-icon-key" v-hasPermi="['mcerp:system:user:edit']">分配权限</el-dropdown-item>
                </el-dropdown-menu>
              </el-dropdown>
            </template>
          </el-table-column>
        </el-table>
        <pagination v-show="total > 0" :total="total" :page.sync="queryParams.pageNum" :limit.sync="queryParams.pageSize" @pagination="getList" />
      </div>

    <!-- 添加或修改用户配置对话框 -->
    <el-dialog :title="title" :visible.sync="open" width="600px" append-to-body>
      <el-form ref="form" :model="form" :rules="rules" label-width="80px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="用户昵称" prop="nickName">
              <el-input v-model="form.nickName" placeholder="请输入用户昵称" maxlength="30" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机号码" prop="phonenumber">
              <el-input v-model="form.phonenumber" placeholder="请输入手机号码" maxlength="11" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" placeholder="请输入邮箱" maxlength="50" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item v-if="form.userId == undefined" label="用户名称" prop="userName">
              <el-input v-model="form.userName" placeholder="请输入用户名称" maxlength="30" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item v-if="form.userId == undefined" label="用户密码" prop="password" :rules="pwdValidator">
              <el-input v-model="form.password" placeholder="请输入用户密码" type="password" maxlength="20" show-password />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="用户性别">
              <el-select v-model="form.sex" placeholder="请选择性别">
                <el-option v-for="dict in dict.type.sys_user_sex" :key="dict.value" :label="dict.label" :value="dict.value"></el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-radio-group v-model="form.status">
                <el-radio v-for="dict in dict.type.sys_normal_disable" :key="dict.value" :label="dict.value">{{ dict.label }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" placeholder="请输入内容"></el-input>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <div slot="footer" class="dialog-footer">
        <el-button type="primary" @click="submitForm">确 定</el-button>
        <el-button @click="cancel">取 消</el-button>
      </div>
    </el-dialog>
    <!-- 分配权限配置对话框（菜单树勾选，保存写 SOYS 本地权限存储） -->
    <el-dialog :title="authTitle" :visible.sync="authOpen" width="820px" append-to-body>
      <el-form ref="authForm" label-width="100px">
        <el-form-item label="菜单权限">
          <el-checkbox v-model="menuExpand" @change="handleCheckedTreeExpand($event, 'menu')">展开/折叠</el-checkbox>
          <el-checkbox v-model="menuNodeAll" @change="handleCheckedTreeNodeAll($event, 'menu')">全选/全不选</el-checkbox>
          <el-checkbox v-model="menuCheckStrictly" @change="handleCheckedTreeConnect($event, 'menu')">父子联动</el-checkbox>
          <el-tree
            class="tree-border"
            :data="menuOptions"
            show-checkbox
            default-expand-all
            ref="menu"
            node-key="menuId"
            :check-strictly="!menuCheckStrictly"
            empty-text="加载中，请稍候"
            :props="{ label: 'menuName', children: 'children' }"
          ></el-tree>
        </el-form-item>
      </el-form>
      <div slot="footer" class="dialog-footer">
        <el-button @click="authOpen = false">取 消</el-button>
        <el-button type="primary" @click="submitAuth">确 定</el-button>
      </div>
    </el-dialog>

    <!-- 用户详情抽屉 -->
    <user-view-drawer ref="userViewRef" />
  </div>
</template>

<script>
import { listUser, getUser, delUser, addUser, updateUser, changeUserStatus, getAuthRole, saveUserPerms } from "@/api/system/user"
import UserViewDrawer from "./view"
import passwordRule from "@/utils/passwordRule"

export default {
  name: "User",
  mixins: [passwordRule],
  dicts: ['sys_normal_disable', 'sys_user_sex'],
  components: { UserViewDrawer },
  data() {
    return {
      // 分配权限弹窗（菜单树勾选，保存写 SOYS 本地权限存储）
      authOpen: false,
      authTitle: "分配权限",
      authUser: null,
      menuOptions: [],
      menuExpand: true,
      menuNodeAll: false,
      menuCheckStrictly: true,
      // 遮罩层
      loading: true,
      // 选中数组
      ids: [],
      // 非单个禁用
      single: true,
      // 非多个禁用
      multiple: true,
      // 显示搜索条件
      showSearch: true,
      // 总条数
      total: 0,
      // 用户表格数据
      userList: null,
      // 弹出层标题
      title: "",
      // 是否显示弹出层
      open: false,
      // 默认密码
      initPassword: undefined,
      // 日期范围
      dateRange: [],
      // 表单参数
      form: {},
      // 查询参数
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        userName: undefined,
        phonenumber: undefined,
        status: undefined
      },
      // 列信息
      columns: {
        userId: { label: '用户编号', visible: true },
        userName: { label: '用户名称', visible: true },
        nickName: { label: '用户昵称', visible: true },
        phonenumber: { label: '手机号码', visible: true },
        status: { label: '状态', visible: true },
        createTime: { label: '创建时间', visible: true }
      },
      // 表单校验
      rules: {
        userName: [
          { required: true, message: "用户名称不能为空", trigger: "blur" },
          { min: 2, max: 20, message: '用户名称长度必须介于 2 和 20 之间', trigger: 'blur' }
        ],
        nickName: [
          { required: true, message: "用户昵称不能为空", trigger: "blur" }
        ],
        email: [
          {
            type: "email",
            message: "请输入正确的邮箱地址",
            trigger: ["blur", "change"]
          }
        ],
        phonenumber: [
          {
            pattern: /^1[3|4|5|6|7|8|9][0-9]\d{8}$/,
            message: "请输入正确的手机号码",
            trigger: "blur"
          }
        ]
      }
    }
  },
  computed: {
    /**
     * 当前登录账号名。
     * 后端 AuthServiceImpl 下发的 userId 是玩家名字符串（并非列表行的数字主键），
     * 因此“是否本人”只能按 userName 精确拼写比较（Admin 与 admin 是不同身份）。
     */
    currentUserName() {
      return this.$store.getters.name
    },
    /** 批量选中项是否包含当前登录账号（用于禁用批量删除，后端仍是最终校验） */
    selectionContainsSelf() {
      const name = this.currentUserName
      if (!name || !this.userList || !this.ids.length) {
        return false
      }
      return this.userList.some(u => u.userName === name && this.ids.indexOf(u.userId) !== -1)
    }
  },
  created() {
    this.getList()
    this.getConfigKey("sys.user.initPassword").then(response => {
      this.initPassword = response.msg
    })
  },
  methods: {
    /** 是否为当前登录账号（按 userName 精确拼写比较，与后端自删校验一致） */
    isCurrentUser(row) {
      const name = this.currentUserName
      return !!name && !!row && row.userName === name
    },
    /** 查询用户列表 */
    getList() {
      this.loading = true
      listUser(this.addDateRange(this.queryParams, this.dateRange)).then(response => {
        this.userList = response.rows
        this.total = response.total
        this.loading = false
      })
    },
    // 用户状态修改
    handleStatusChange(row) {
      let text = row.status === "0" ? "启用" : "停用"
      this.$modal.confirm('确认要"' + text + '""' + row.userName + '"用户吗？').then(function() {
        return changeUserStatus(row.userId, row.status)
      }).then(() => {
        this.$modal.msgSuccess(text + "成功")
      }).catch(function() {
        row.status = row.status === "0" ? "1" : "0"
      })
    },
    // 取消按钮
    cancel() {
      this.open = false
      this.reset()
    },
    // 表单重置
    reset() {
      this.form = {
        userId: undefined,
        userName: undefined,
        nickName: undefined,
        password: undefined,
        phonenumber: undefined,
        email: undefined,
        sex: undefined,
        status: "0",
        remark: undefined
      }
      this.resetForm("form")
    },
    /** 搜索按钮操作 */
    handleQuery() {
      this.queryParams.pageNum = 1
      this.getList()
    },
    /** 重置按钮操作 */
    resetQuery() {
      this.dateRange = []
      this.resetForm("queryForm")
      this.handleQuery()
    },
    // 多选框选中数据
    handleSelectionChange(selection) {
      this.ids = selection.map(item => item.userId)
      this.single = selection.length != 1
      this.multiple = !selection.length
    },
    // 更多操作触发
    handleCommand(command, row) {
      switch (command) {
        case "handleAuthPerm":
          this.handleAuthPerm(row)
          break
        default:
          break
      }
    },
    /** 新增按钮操作 */
    handleAdd() {
      this.reset()
      getUser().then(response => {
        this.open = true
        this.title = "添加用户"
        this.form.password = this.initPassword
      })
    },
    /** 修改按钮操作 */
    handleUpdate(row) {
      this.reset()
      const userId = row.userId || this.ids
      getUser(userId).then(response => {
        this.form = response.data
        this.open = true
        this.title = "修改用户"
        this.form.password = ""
      })
    },
    /** 分配权限操作：菜单树勾选（后端 menuTree），回显已分配 perms，保存写 SOYS 本地权限存储 */
    handleAuthPerm(row) {
      getAuthRole(row.userId).then(response => {
        const d = response.data || response
        this.authUser = row
        this.menuOptions = d.menuTree || []
        this.authTitle = "分配权限 - " + row.userName
        this.authOpen = true
        this.$nextTick(() => {
          const tree = this.$refs.menu
          if (!tree) return
          this.menuNodeAll = false
          const perms = d.perms || []
          const checkedKeys = []
          const walk = nodes => {
            nodes.forEach(n => {
              if (n.perms && perms.includes(n.perms)) checkedKeys.push(n.menuId)
              if (n.children && n.children.length) walk(n.children)
            })
          }
          walk(this.menuOptions)
          tree.setCheckedKeys(checkedKeys)
        })
      })
    },
    /** 展开/折叠菜单树 */
    handleCheckedTreeExpand(value, type) {
      if (type === 'menu') {
        const tree = this.$refs.menu
        if (!tree) return
        for (let i = 0; i < tree.store._getAllNodes().length; i++) {
          tree.store._getAllNodes()[i].expanded = value
        }
      }
    },
    /** 全选/全不选 */
    handleCheckedTreeNodeAll(value, type) {
      if (type === 'menu') {
        const tree = this.$refs.menu
        if (!tree) return
        for (let i = 0; i < tree.store._getAllNodes().length; i++) {
          tree.store._getAllNodes()[i].checked = value
        }
      }
    },
    /** 父子联动切换后重新计算勾选 */
    handleCheckedTreeConnect(value, type) {
      if (type === 'menu') {
        const tree = this.$refs.menu
        if (!tree) return
        const keys = tree.getCheckedKeys().concat(tree.getHalfCheckedKeys())
        tree.setCheckedKeys(keys)
      }
    },
    /** 提交权限：树勾选节点 → 菜单 perms 集合 → 写 SOYS 本地权限存储 */
    submitAuth() {
      if (!this.authUser) return
      const tree = this.$refs.menu
      if (!tree) return
      const checkedKeys = tree.getCheckedKeys()
      const perms = []
      const walk = nodes => {
        nodes.forEach(n => {
          if (checkedKeys.indexOf(n.menuId) !== -1 && n.perms) perms.push(n.perms)
          if (n.children && n.children.length) walk(n.children)
        })
      }
      walk(this.menuOptions)
      saveUserPerms(this.authUser.userName, perms).then(() => {
        this.$modal.msgSuccess("保存成功")
        this.authOpen = false
      }).catch(() => {})
    },
    /** 提交按钮 */
    submitForm() {
      this.$refs["form"].validate(valid => {
        if (valid) {
          if (this.form.userId != undefined) {
            updateUser(this.form).then(() => {
              this.$modal.msgSuccess("修改成功")
              this.open = false
              this.getList()
            })
          } else {
            addUser(this.form).then(() => {
              this.$modal.msgSuccess("新增成功")
              this.open = false
              this.getList()
            })
          }
        }
      })
    },
    /** 删除按钮操作 */
    handleDelete(row) {
      // row 来自顶部工具栏时是点击事件对象，没有 userId → 走批量 ids
      if (row && row.userId && this.isCurrentUser(row)) {
        this.$modal.msgWarning("不能删除当前登录账号")
        return
      }
      if ((!row || !row.userId) && this.selectionContainsSelf) {
        this.$modal.msgWarning("选中项包含当前登录账号，不能删除")
        return
      }
      const userIds = row.userId || this.ids
      this.$modal.confirm('是否确认删除用户编号为"' + userIds + '"的数据项？').then(function() {
        return delUser(userIds)
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess("删除成功")
      }).catch(() => {})
    },
    /** 详情按钮操作 */
    handleViewData(row) {
      this.$refs.userViewRef.open(row.userId)
    }
  }
}
</script>
