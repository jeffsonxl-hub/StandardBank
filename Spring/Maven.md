maven帮组工程进行jar包管理以及父子工程构建的服务
- jar包自动管理
	- 由maven自动给程序导入jar包
	- pom.xml 中配置工程所需的jar
	- maven有一个远程仓库，包含了所有的jar包，本地只需要连接到这个仓库，就可以自动将相应的jar包下载到本地在导入到工程中
	- 本地仓库位于username\.m2\，**仓库的配置在该目录下settings.xml文件中**
	-阿里云镜像配置
	```maven
	<mirror>
		<id>alimaven</id>
		<mirrorOf>central</mirrorOf>
		<name>aliyun maven</name>
		<url>http://maven.aliyun.com/nexus/content/groups/public/</url>
	</mirror>
	```
	